package ui.swing;

import calculator.PensForecast;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.AppStatus;
import model.PensionType;
import model.Role;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

final class TcpSession implements AutoCloseable {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int CONNECT_TIMEOUT_MS = 3_000;
    private static final int READ_TIMEOUT_MS = 8_000;

    private final Socket socket;
    private final BufferedReader input;
    private final OutputStream output;

    static TcpSession connect(String host, int port) throws IOException {
        var socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(READ_TIMEOUT_MS);
            return new TcpSession(socket);
        } catch (IOException | RuntimeException error) {
            try {
                socket.close();
            } catch (IOException closeError) {
                error.addSuppressed(closeError);
            }
            throw error;
        }
    }

    private TcpSession(Socket socket) throws IOException {
        this.socket = socket;
        input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        output = socket.getOutputStream();
    }

    Identity login(String login, char[] password) throws IOException {
        return JSON.treeToValue(send(new Request("LOGIN", null, login, password)), Identity.class);
    }

    PensForecast forecast(PensionType type) throws IOException {
        return JSON.treeToValue(send(new Request("FORECAST", type, null, null)), PensForecast.class);
    }

    List<Application> applications(boolean admin) throws IOException {
        var reply = send(Request.action(admin ? "ADMIN_APPLICATIONS" : "APPLICATIONS"));
        return JSON.readerForListOf(Application.class).readValue(reply.traverse(JSON));
    }

    void ping() throws IOException {
        send(Request.action("PING"));
    }

    void logout() throws IOException {
        send(Request.action("LOGOUT"));
    }

    private JsonNode send(Request request) throws IOException {
        byte[] frame = JSON.writeValueAsBytes(request);
        try {
            output.write(frame);
            output.write('\n');
            output.flush();
        } finally {
            if (request.password() != null) {
                Arrays.fill(frame, (byte) 0);
            }
        }

        String line = input.readLine();
        if (line == null) {
            throw new IOException("Сервер закрыл соединение");
        }
        var reply = JSON.readValue(line, Reply.class);
        if (reply == null) {
            throw new IOException("Сервер отправил пустой ответ");
        }
        if (!reply.ok()) {
            throw new ServerError(reply.code(), reply.message());
        }
        if (reply.data() == null || reply.data().isNull()) {
            throw new IOException("В ответе сервера отсутствуют данные");
        }
        return reply.data();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Request(String action, PensionType pensionType, String login, char[] password) {
        static Request action(String action) {
            return new Request(action, null, null, null);
        }
    }

    private record Reply(boolean ok, String code, String message, JsonNode data) {
    }

    record Identity(String login, Role role) {
        Identity {
            Objects.requireNonNull(login);
            Objects.requireNonNull(role);
        }
    }

    record Application(long id, PensionType pensionType, AppStatus status, BigDecimal assignedAmount) {
    }

    static final class ServerError extends IOException {
        private final String code;

        ServerError(String code, String message) {
            super(message == null || message.isBlank() ? "Сервер отклонил запрос" : message);
            this.code = code;
        }

        boolean requiresLogin() {
            return "AUTH_REQUIRED".equals(code);
        }
    }
}
