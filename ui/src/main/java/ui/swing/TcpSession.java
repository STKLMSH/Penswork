package ui.swing;

import calculator.ForecastTimeline;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import model.AppStatus;
import model.EmploymentHistoryView;
import model.PensionType;
import model.Role;
import model.Portal.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class TcpSession implements AutoCloseable {
    private static final ObjectMapper JSON = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .build();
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

    Identity login(String email, char[] password) throws IOException {
        return JSON.treeToValue(send(new Request("LOGIN", null, email, password)), Identity.class);
    }

    ForecastTimeline timeline(PensionType type) throws IOException {
        return JSON.treeToValue(send(Map.of("action", "FORECAST_TIMELINE", "pensionType", type)),
                ForecastTimeline.class);
    }

    void register(Registration registration, char[] password) throws IOException {
        send(Map.of("action", "REGISTER", "registration", registration, "password", password));
    }

    EmploymentHistoryView employmentHistory() throws IOException {
        return JSON.treeToValue(send(Request.action("EMPLOYMENT_HISTORY")), EmploymentHistoryView.class);
    }

    void addEmployment(EmploymentInput entry) throws IOException {
        send(Map.of("action", "EMPLOYMENT_ADD", "employment", entry));
    }

    List<Application> applications(boolean admin) throws IOException {
        return list(admin ? "PENSION_ADMIN_CASES" : "PENSION_CASES", Application.class);
    }

    List<PensionStats> pensionStatistics() throws IOException {
        return list("PENSION_STATISTICS", PensionStats.class);
    }

    List<PensionNotice> notices() throws IOException {
        return list("PENSION_NOTICES", PensionNotice.class);
    }

    AdminOverview dashboard() throws IOException {
        var counts = JSON.treeToValue(send(Request.action("ADMIN_DASHBOARD")), Dashboard.class);
        return new AdminOverview(counts, applications(true));
    }

    List<UserProfile> users() throws IOException {
        return list("ADMIN_USERS", UserProfile.class);
    }

    void deleteUser(long id) throws IOException {
        actionOn("ADMIN_DELETE_USER", id);
    }

    List<Vacancy> moderationQueue() throws IOException {
        return list("ADMIN_VACANCIES", Vacancy.class);
    }

    void approveVacancy(long id) throws IOException {
        actionOn("ADMIN_APPROVE_VACANCY", id);
    }

    void rejectVacancy(long id, String reason) throws IOException {
        send(Map.of("action", "ADMIN_REJECT_VACANCY", "id", id, "reason", reason));
    }

    void submitPension(PensionType type) throws IOException {
        send(Map.of("action", "PENSION_SUBMIT", "pensionType", type));
    }

    void startReview(long id) throws IOException {
        actionOn("PENSION_START_REVIEW", id);
    }

    void approvePension(long id) throws IOException {
        actionOn("PENSION_APPROVE", id);
    }

    void rejectPension(long id, String reason) throws IOException {
        send(Map.of("action", "PENSION_REJECT", "id", id, "reason", reason));
    }

    List<Vacancy> vacancies(boolean employer) throws IOException {
        return list(employer ? "EMPLOYER_VACANCIES" : "VACANCIES", Vacancy.class);
    }

    List<VacancyResponse> vacancyResponses() throws IOException {
        return list("VACANCY_RESPONSES", VacancyResponse.class);
    }

    void createVacancy(VacancyInput vacancy) throws IOException {
        send(Map.of("action", "VACANCY_CREATE", "vacancy", vacancy));
    }

    void setPublication(long id, boolean publish) throws IOException {
        actionOn(publish ? "VACANCY_PUBLISH" : "VACANCY_HIDE", id);
    }

    void applyForVacancy(long id) throws IOException {
        actionOn("VACANCY_APPLY", id);
    }

    void decideResponse(long id, boolean accepted) throws IOException {
        actionOn(accepted ? "VACANCY_ACCEPT" : "VACANCY_REJECT", id);
    }

    private void actionOn(String action, long id) throws IOException {
        send(Map.of("action", action, "id", id));
    }

    private <T> List<T> list(String action, Class<T> type) throws IOException {
        return JSON.readerForListOf(type).readValue(send(Request.action(action)).traverse(JSON));
    }

    void ping() throws IOException {
        send(Request.action("PING"));
    }

    void logout() throws IOException {
        send(Request.action("LOGOUT"));
    }

    private JsonNode send(Object request) throws IOException {
        byte[] frame = JSON.writeValueAsBytes(request);
        try {
            output.write(frame);
            output.write('\n');
            output.flush();
        } finally {
            Arrays.fill(frame, (byte) 0);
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

    record Identity(String login, Role role, String fullName) {
        Identity {
            Objects.requireNonNull(login);
            Objects.requireNonNull(role);
            if (fullName == null || fullName.isBlank()) fullName = login;
        }
    }

    record Application(long id, String applicant, PensionType pensionType, AppStatus status,
                       LocalDateTime createdAt, BigDecimal assignedAmount, String rejectionReason) {
    }

    record AdminOverview(Dashboard counts, List<Application> cases) {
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
