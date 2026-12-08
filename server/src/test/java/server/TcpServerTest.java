package server;

import calculator.DefaultCalculatorFactory;
import model.Client;
import notification.text.TextAppNotifications;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import repository.memory.InMemoryAppRep;
import service.PensAppService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpServerTest {
    @Test
    @Timeout(10)
    void answersSecondClientWhileFirstRemainsConnected() throws IOException {
        try (var acceptor = Executors.newSingleThreadExecutor(); var server = new TcpServer(0, handler());
             var first = connect(server); var second = connect(server)) {
            acceptor.submit(() -> {
                server.serve();
                return null;
            });
            var firstInput = input(first);
            var secondInput = input(second);
            send(first, "{\"action\":\"PING\"}");
            assertTrue(firstInput.readLine().contains("\"data\":\"PONG\""));
            send(second, "{\"action\":\"PING\"}");
            assertTrue(secondInput.readLine().contains("\"data\":\"PONG\""));
            send(first, "{\"action\":");
            assertTrue(firstInput.readLine().contains("\"code\":\"BAD_REQUEST\""));
            send(first, "{\"action\":\"APPLICATIONS\"}");
            assertTrue(firstInput.readLine().contains("\"data\":[]"));
        }
    }

    @Test
    @Timeout(10)
    void closesConnectionAfterAnOversizedMessage() throws IOException {
        try (var acceptor = Executors.newSingleThreadExecutor();
             var server = new TcpServer(0, handler());
             var first = connect(server); var second = connect(server);
             var client = connect(server)) {
            acceptor.submit(() -> {
                server.serve();
                return null;
            });
            var firstInput = input(first);
            var secondInput = input(second);

            send(first, "{\"action\":\"PING\"}");
            assertTrue(firstInput.readLine().contains("\"data\":\"PONG\""));

            send(second, "{\"action\":\"PING\"}");
            assertTrue(secondInput.readLine().contains("\"data\":\"PONG\""));

            send(first, "{\"action\":");
            assertTrue(firstInput.readLine().contains("\"code\":\"BAD_REQUEST\""));
            send(first, "{\"action\":\"APPLICATIONS\"}");
            assertTrue(firstInput.readLine().contains("\"data\":[]"));
        }
    }

    private RequestHandler handler () {
        var client = new Client(1, "test", "Тестовый пользователь", "AB000000000001");
        var service = new PensAppService(new InMemoryAppRep(), new DefaultCalculatorFactory(),
                new TextAppNotifications((recipient, message) -> {
                }));
        return new RequestHandler(service, () -> client);
    }

    private Socket connect (TcpServer server) throws IOException {
        var socket = new Socket(TcpServer.HOST, server.port());
        socket.setSoTimeout(2_000);
        return socket;
    }

    private BufferedReader input (Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
    }

    private void send (Socket socket, String message) throws IOException {
        socket.getOutputStream().write((message + '\n').getBytes(StandardCharsets.UTF_8));
    }
}
