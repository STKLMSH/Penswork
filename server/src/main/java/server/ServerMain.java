package server;

import calculator.DefaultCalculatorFactory;
import notification.text.TextAppNotifications;
import repository.hibernate.HibernateAppRep;
import repository.hibernate.HibernateSessions;
import repository.jdbc.Database;
import repository.jdbc.JdbcAccounts;
import repository.jdbc.JdbcPeople;
import repository.jdbc.JdbcPensionNotices;
import repository.jdbc.JdbcVacancies;
import service.PensAppService;

import java.io.IOException;

public final class ServerMain {
    private static final String DEFAULT_PORT = "5050";

    private ServerMain() {
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PENSWORK_SERVER_PORT", DEFAULT_PORT));
        var database = database();
        var accounts = new JdbcAccounts(database);
        var people = new JdbcPeople(database);
        var notices = new JdbcPensionNotices(database);
        String brokers = System.getenv().getOrDefault("PENSWORK_KAFKA_BOOTSTRAP", "").strip();
        try (var sessions = HibernateSessions.open(database);
             var kafka = new KafkaPensionNotices(brokers, notices)) {
            var notifications = new TextAppNotifications((client, text) -> System.out.println(text));
            var service = new PensAppService(new HibernateAppRep(sessions),
                    new DefaultCalculatorFactory(), notifications);
            var handler = new RequestHandler(service, accounts::findByEmail, people::loadClient,
                    accounts, people, new JdbcVacancies(database),
                    userId -> notices.forApplicant(userId, !brokers.isEmpty()), accounts::isActive);
            try (var server = new TcpServer(port, handler)) {
                System.out.printf("Penswork TCP запущен на %s:%d%n", TcpServer.HOST, server.port());
                server.serve();
            }
        }
    }

    static Database database() {
        return new Database(required("PENSWORK_DB_URL"), required("PENSWORK_DB_USER"),
                required("PENSWORK_DB_PASSWORD"));
    }

    static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Задайте переменную " + key);
        }
        return value;
    }
}
