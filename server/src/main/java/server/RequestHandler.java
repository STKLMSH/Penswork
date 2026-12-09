package server;

import model.AppStatus;
import model.Client;
import model.PensApp;
import model.PensionType;
import model.Role;
import repository.jdbc.JdbcAccounts.Account;
import service.PensAppService;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongFunction;

final class RequestHandler {
    private final PensAppService service;
    private final Function<String, Optional<Account>> accounts;
    private final LongFunction<Client> clientLoader;

    RequestHandler(PensAppService service, Function<String, Optional<Account>> accounts,
                   LongFunction<Client> clientLoader) {
        this.service = service;
        this.accounts = accounts;
        this.clientLoader = clientLoader;
    }

    Response handle(Request request, Session session) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return Response.error("BAD_REQUEST", "Укажите действие в поле action");
        }
        return switch (request.action()) {
            case "PING" -> Response.ok("PONG");
            case "LOGIN" -> login(request, session);
            case "LOGOUT" -> logout(session);
            case "FORECAST" -> withRole(session, Role.CLIENT,
                    user -> forecast(request.pensionType(), user.id()));
            case "APPLICATIONS" -> withRole(session, Role.CLIENT,
                    user -> summaries(service.findByApplicant(clientLoader.apply(user.id()))));
            case "ADMIN_APPLICATIONS" -> withRole(session, Role.ADMIN,
                    user -> summaries(service.findAll()));
            default -> Response.error("UNKNOWN_ACTION", "Действие не поддерживается");
        };
    }

    private Response login(Request request, Session session) {
        session.user = null;
        if (request.login() == null || request.login().isBlank()
                || request.password() == null || request.password().isBlank()) {
            return Response.error("BAD_REQUEST", "Укажите логин и пароль");
        }
        char[] password = request.password().toCharArray();
        try {
            var account = accounts.apply(request.login()).orElse(null);
            if (account == null || !PasswordHashes.matches(password, account.passwordHash())) {
                return Response.error("INVALID_CREDENTIALS", "Неверный логин или пароль");
            }
            session.user = new SessionUser(account.id(), account.login(), account.role());
            return Response.ok(new Identity(session.user.login(), session.user.role()));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private Response logout(Session session) {
        session.user = null;
        return Response.ok("LOGGED_OUT");
    }

    private Response withRole(Session session, Role role, Function<SessionUser, Response> action) {
        var user = session.user;
        if (user == null) {
            return Response.error("AUTH_REQUIRED", "Войдите в систему");
        }
        if (user.role() != role) {
            return Response.error("FORBIDDEN", "Недостаточно прав для этого действия");
        }
        return action.apply(user);
    }

    private Response forecast(PensionType type, long userId) {
        if (type == null) {
            return Response.error("BAD_REQUEST", "Укажите вид пенсии в поле pensionType");
        }
        return Response.ok(service.forecast(clientLoader.apply(userId), type));
    }

    private Response summaries(List<PensApp> applications) {
        return Response.ok(applications.stream()
                .map(app -> new AppSummary(app.getId(), app.getPensionType(),
                        app.getStatus(), app.getAssignedAmount().orElse(null)))
                .toList());
    }

    static final class Session {
        private SessionUser user;
    }

    private record SessionUser(long id, String login, Role role) {
    }

    record Identity(String login, Role role) {
    }

    record Request(String action, PensionType pensionType, String login, String password) {
    }

    record Response(boolean ok, String code, String message, Object data) {
        static Response ok(Object data) {
            return new Response(true, "OK", null, data);
        }
        static Response error(String code, String message) {
            return new Response(false, code, message, null);
        }
    }

    record AppSummary(long id, PensionType pensionType, AppStatus status, BigDecimal assignedAmount) {
    }
}