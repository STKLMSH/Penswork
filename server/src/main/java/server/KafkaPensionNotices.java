package server;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import repository.jdbc.JdbcPensionNotices;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class KafkaPensionNotices implements AutoCloseable {
    private static final String TOPIC = "penswork.pension-decisions";
    private static final String GROUP = "penswork-pension-notices-v1";
    private static final System.Logger LOG = System.getLogger(KafkaPensionNotices.class.getName());

    private final JdbcPensionNotices notices;
    private final ObjectMapper json = new ObjectMapper();
    private final Thread publisher;
    private final Thread subscriber;

    KafkaPensionNotices(String brokers, JdbcPensionNotices notices) {
        this.notices = notices;
        publisher = Thread.ofPlatform().daemon().name("penswork-kafka-publisher").unstarted(() ->
                repeat(() -> publish(brokers)));
        subscriber = Thread.ofPlatform().daemon().name("penswork-kafka-subscriber").unstarted(() ->
                repeat(() -> subscribe(brokers)));
        if (!brokers.isBlank()) {
            publisher.start();
            subscriber.start();
        }
    }

    private void publish(String brokers) throws Exception {
        try (var producer = new KafkaProducer<String, String>(Map.of(
                "bootstrap.servers", brokers, "enable.idempotence", true, "acks", "all",
                "max.block.ms", 5_000, "request.timeout.ms", 4_000, "delivery.timeout.ms", 8_000),
                new StringSerializer(), new StringSerializer())) {
            while (!Thread.currentThread().isInterrupted()) {
                for (long id : notices.pending()) {
                    var event = new ProducerRecord<>(TOPIC, Long.toString(id), json.writeValueAsString(new Decision(id)));
                    producer.send(event).get(9, TimeUnit.SECONDS);
                    notices.published(id);
                }
                Thread.sleep(500);
            }
        }
    }

    private void subscribe(String brokers) {
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
                "bootstrap.servers", brokers, "group.id", GROUP,
                "auto.offset.reset", "earliest", "enable.auto.commit", false),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(TOPIC));
            while (!Thread.currentThread().isInterrupted()) {
                var events = consumer.poll(Duration.ofSeconds(1));
                for (var event : events) {
                    try {
                        var decision = json.readValue(event.value(), Decision.class);
                        if (decision != null && decision.eventId() > 0) notices.receive(decision.eventId());
                    } catch (JsonProcessingException error) {
                        LOG.log(System.Logger.Level.WARNING, "Некорректное событие решения пропущено");
                    }
                }
                if (!events.isEmpty()) consumer.commitSync();
            }
        }
    }

    private static void repeat(KafkaTask task) {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                task.run();
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            } catch (Exception error) {
                if (Thread.currentThread().isInterrupted()) return;
                LOG.log(System.Logger.Level.WARNING, "Канал уведомлений повторит подключение", error);
                try {
                    Thread.sleep(2_000);
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    @Override
    public void close() {
        publisher.interrupt();
        subscriber.interrupt();
    }

    private record Decision(long eventId) {
    }

    @FunctionalInterface
    private interface KafkaTask {
        void run() throws Exception;
    }
}
