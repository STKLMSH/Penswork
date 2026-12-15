package server;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import server.RequestHandler.Request;
import server.RequestHandler.Response;
import server.RequestHandler.Session;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class TcpServer implements AutoCloseable {
    static final String HOST = "127.0.0.1";
    private static final int WORKERS = 4;
    private static final int WAITING_CLIENTS = 16;
    private static final int CLIENT_TIMEOUT_MS = 10_000;
    private static final int MAX_REQUEST_BYTES = 16 * 1024;
    private static final System.Logger LOG = System.getLogger(TcpServer.class.getName());

    private final RequestHandler handler;
    private final ServerSocket listener;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(
            WORKERS, WORKERS, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(WAITING_CLIENTS));
    private final ObjectMapper json = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
            .build();

    TcpServer(int port, RequestHandler handler) throws IOException {
        this.handler = handler;
        listener = new ServerSocket(port, WAITING_CLIENTS, InetAddress.getByName(HOST));
    }

    int port() {
        return listener.getLocalPort();
    }

    void serve() throws IOException {
        while (!listener.isClosed()) {
            try {
                dispatch(listener.accept());
            } catch (SocketException e) {
                if (!listener.isClosed()) {
                    throw e;
                }
            }
        }
    }

    private void dispatch(Socket client) {
        clients.add(client);
        try {
            workers.execute(() -> serveClient(client));
        } catch (RejectedExecutionException e) {
            release(client);
        }
    }

    private void serveClient(Socket client) {
        try (client; var input = new BufferedInputStream(client.getInputStream());
             var output = client.getOutputStream()) {
            client.setSoTimeout(CLIENT_TIMEOUT_MS);
            var session = new Session();
            try {
                for (byte[] frame; (frame = readFrame(input)) != null; ) {
                    write(output, reply(frame, session));
                }
            } catch (FrameTooLarge e) {
                write(output, Response.error("BAD_REQUEST", "Запрос превышает 16 КиБ"));
            }
        } catch (SocketTimeoutException ignored) {
            // Неактивное соединение освобождает рабочий поток
        } catch (IOException e) {
            LOG.log(System.Logger.Level.DEBUG, "Соединение завершено", e);
        } finally {
            clients.remove(client);
        }
    }

    private byte[] readFrame(InputStream input) throws IOException {
        var buffer = new ByteArrayOutputStream();
        for (int next; (next = input.read()) != -1; ) {
            if (next == '\n') {
                return buffer.toByteArray();
            }
            if (buffer.size() == MAX_REQUEST_BYTES) {
                throw new FrameTooLarge();
            }
            buffer.write(next);
        }
        return null;
    }

        private Response reply ( byte[] frame, Session session){
            try {
                return handler.handle(json.readValue(frame, Request.class), session);
            } catch (JsonProcessingException e) {
                return Response.error("BAD_REQUEST", "Проверьте JSON и значения полей");
            } catch (IOException | RuntimeException e) {
                LOG.log(System.Logger.Level.ERROR, "Ошибка обработки запроса", e);
                return Response.error("INTERNAL_ERROR", "Сервер не смог обработать запрос");
            }
        }

        private void write (OutputStream output, Response response) throws IOException {
            output.write(json.writeValueAsBytes(response));
            output.write('\n');
            output.flush();
        }

        private void release (Socket client){
            clients.remove(client);
            try {
                client.close();
            } catch (IOException e) {
                LOG.log(System.Logger.Level.DEBUG, "Не удалось закрыть соединение", e);
            }
        }

        @Override
        public void close () throws IOException {
            try {
                listener.close();
            } finally {
                workers.shutdownNow();
                clients.forEach(this::release);
            }
        }

        private static final class FrameTooLarge extends IOException {
        }
    }
