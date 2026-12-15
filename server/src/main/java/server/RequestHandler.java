package server;

import calculator.ForecastTimeline;
import exception.ApplicationNotFoundException;
import exception.BusinessRuleException;
import exception.InvalidStatusTransitionException;
import model.AppStatus;
import model.Client;
import model.EmploymentHistoryView;
import model.PensApp;
import model.PensionType;
import model.Role;
import model.Portal.EmploymentInput;
import model.Portal.PensionNotice;
import model.Portal.PensionStats;
import model.Portal.Registration;
import model.Portal.VacancyInput;
import repository.jdbc.JdbcAccounts;
import repository.jdbc.JdbcAccounts.Account;
import repository.jdbc.JdbcPeople;
import repository.jdbc.JdbcVacancies;
import service.PensAppService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.LongPredicate;
import java.util.stream.Collectors;

final class RequestHandler {
    private final PensAppService service;
    private final Function<String, Optional<Account>> accounts;
    private final LongFunction<Client> clientLoader;
    private final JdbcAccounts accountStore;
    private final LongPredicate activeAccount;
    private final JdbcPeople people;
    private final JdbcVacancies vacancies;
    private final LongFunction<List<PensionNotice>> notices;

    RequestHandler(PensAppService service, Function<String, Optional<Account>> accounts,
                   LongFunction<Client> clientLoader, JdbcAccounts accountStore, JdbcPeople people,
                   JdbcVacancies vacancies, LongFunction<List<PensionNotice>> notices, LongPredicate activeAccount) {
        this.service = service;
        this.accounts = accounts;
        this.clientLoader = clientLoader;
        this.accountStore = accountStore;
        this.activeAccount = activeAccount;
        this.people = people;
        this.vacancies = vacancies;
        this.notices = notices;
    }

    Response handle(Request request, Session session) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return Response.error("BAD_REQUEST", "Укажите действие в поле action");
        }
        try {
            return dispatch(request, session);
        } catch (ApplicationNotFoundException error) {
            return Response.error("NOT_FOUND", error.getMessage());
        } catch (BusinessRuleException | InvalidStatusTransitionException error) {
            return Response.error("CONFLICT", error.getMessage());
        } catch (IllegalArgumentException error) {
            return Response.error("BAD_REQUEST", error.getMessage());
        }
    }

    private Response dispatch(Request request, Session session) {
        return switch (request.action()) {
            case "PING" -> Response.ok("PONG");
            case "LOGIN" -> login(request, session);
            case "LOGOUT" -> logout(session);
            case "REGISTER" -> register(request);
            case "FORECAST" -> withRole(session, Role.CLIENT,
                    user -> forecast(request.pensionType(), user.id()));
            case "FORECAST_TIMELINE" -> withRole(session, Role.CLIENT,
                    user -> Response.ok(ForecastTimeline.calculate(clientLoader.apply(user.id()).getEmployHistory(),
                            pensionType(request), LocalDate.now())));
            case "EMPLOYMENT_HISTORY" -> withRole(session, Role.CLIENT,
                    user -> employmentHistory(user.id()));
            case "EMPLOYMENT_ADD" -> withRole(session, Role.CLIENT, user -> addEmployment(user.id(), request.employment()));
            case "APPLICATIONS" -> withRole(session, Role.CLIENT,
                    user -> summaries(service.findByApplicant(clientLoader.apply(user.id()))));
            case "ADMIN_APPLICATIONS" -> withRole(session, Role.ADMIN,
                    user -> summaries(service.findAll()));
            case "PENSION_NOTICES" -> withRole(session, Role.CLIENT, user -> Response.ok(notices.apply(user.id())));
            case "PENSION_CASES" -> withRole(session, Role.CLIENT,
                    user -> cases(service.findByApplicant(clientLoader.apply(user.id()))));
            case "PENSION_STATISTICS" -> withRole(session, Role.ADMIN, user -> pensionStatistics());
            case "PENSION_ADMIN_CASES" -> withRole(session, Role.ADMIN, user -> cases(service.findAll()));
            case "PENSION_SUBMIT" -> withRole(session, Role.CLIENT,
                    user -> Response.ok(service.submit(clientLoader.apply(user.id()), pensionType(request)).getId()));
            case "PENSION_START_REVIEW" -> withRole(session, Role.ADMIN, user ->
                    Response.ok(service.startReview(id(request), people.loadAdmin(user.id())).getId()));
            case "PENSION_APPROVE", "PENSION_REJECT" -> withRole(session, Role.ADMIN,
                    user -> decidePension(request, user.id()));
            case "VACANCIES" -> withRole(session, Role.CLIENT, user -> Response.ok(vacancies.available(user.id())));
            case "VACANCY_APPLY" -> withRole(session, Role.CLIENT, user -> {
                vacancies.apply(user.id(), id(request));
                return Response.ok("SUBMITTED");
            });
            case "EMPLOYER_VACANCIES" -> withRole(session, Role.EMPLOYER, user -> Response.ok(vacancies.owned(user.id())));
            case "VACANCY_CREATE" -> withRole(session, Role.EMPLOYER, user -> createVacancy(user.id(), request.vacancy()));
            case "VACANCY_PUBLISH", "VACANCY_HIDE" -> withRole(session, Role.EMPLOYER, user -> {
                boolean submitForReview = request.action().equals("VACANCY_PUBLISH");
                vacancies.setPublication(user.id(), id(request), submitForReview);
                return Response.ok(submitForReview ? "PENDING" : "HIDDEN");
            });
            case "VACANCY_RESPONSES" -> withRole(session, Role.EMPLOYER, user -> Response.ok(vacancies.responses(user.id())));
            case "VACANCY_ACCEPT", "VACANCY_REJECT" -> withRole(session, Role.EMPLOYER, user -> {
                boolean accept = request.action().equals("VACANCY_ACCEPT");
                vacancies.decide(user.id(), id(request), accept);
                return Response.ok(accept ? "ACCEPTED" : "REJECTED");
            });
            case "ADMIN_USERS" -> withRole(session, Role.ADMIN, user -> Response.ok(accountStore.listProfiles()));
            case "ADMIN_DELETE_USER" -> withRole(session, Role.ADMIN, user -> {
                accountStore.delete(id(request));
                return Response.ok("DELETED");
            });
            case "ADMIN_VACANCIES" -> withRole(session, Role.ADMIN, user -> Response.ok(vacancies.forModeration()));
            case "ADMIN_APPROVE_VACANCY", "ADMIN_REJECT_VACANCY" -> withRole(session, Role.ADMIN, user -> {
                boolean approve = request.action().equals("ADMIN_APPROVE_VACANCY");
                String reason = approve ? null : text(request.reason(), "Укажите причину отказа", 500);
                vacancies.moderate(id(request), reason);
                return Response.ok(approve ? "PUBLISHED" : "REJECTED");
            });
            case "ADMIN_DASHBOARD" -> withRole(session, Role.ADMIN, user -> Response.ok(vacancies.dashboard()));
            default -> Response.error("UNKNOWN_ACTION", "Действие не поддерживается");
        };
    }

    private Response register(Request request) {
        var registration = request.registration();
        if (registration == null || registration.role() == null || registration.role() == Role.ADMIN) {
            throw new IllegalArgumentException("Выберите роль соискателя или работодателя");
        }
        String email = text(registration.email(), "Укажите электронную почту", 254)
                .toLowerCase(Locale.ROOT);
        if (!email.matches("[a-z0-9._+%'-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)+")) {
            throw new IllegalArgumentException("Проверьте адрес электронной почты");
        }
        String name = text(registration.firstName(), "Укажите имя", 60);
        String surname = text(registration.lastName(), "Укажите фамилию", 60);
        String passport = text(registration.passportNumber(), "Укажите номер паспорта", 14)
                .toUpperCase(Locale.ROOT);
        if (!Client.validPassportNumber(passport)) {
            throw new IllegalArgumentException("Укажите 2 латинские буквы и 7 цифр или личный номер из 14 символов");
        }
        String organization = registration.role() == Role.EMPLOYER
                ? text(registration.organization(), "Укажите название организации", 160) : null;
        if (request.password() == null || request.password().isBlank()
                || request.password().length() < Registration.MIN_PASSWORD_LENGTH
                || request.password().length() > Registration.MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Укажите пароль длиной от 12 до 100 символов");
        }
        char[] password = request.password().toCharArray();
        try {
            accountStore.register(new Registration(email, name, surname, registration.role(), passport, organization),
                    PasswordHashes.create(password));
            return Response.ok(new Identity(email, registration.role(), name + " " + surname));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private Response addEmployment(long userId, EmploymentInput input) {
        if (input == null || input.monthlySalary() == null
                || input.monthlySalary().signum() <= 0
                || input.monthlySalary().scale() > 2
                || input.monthlySalary().compareTo(new BigDecimal("1000000000000")) >= 0
                || input.endDate() != null && input.endDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Проверьте даты работы и положительный оклад с точностью до копеек");
        }
        var client = clientLoader.apply(userId);
        client.getEmployHistory().addRecord(text(input.employer(), "Укажите работодателя", 160),
                text(input.position(), "Укажите должность", 120), input.startDate(), input.endDate(),
                input.monthlySalary(), record -> people.addEmployment(client, record));
        return Response.ok("SAVED");
    }

    private Response createVacancy(long employerId, VacancyInput input) {
        if (input == null || input.employmentType() == null || input.workMode() == null) {
            throw new IllegalArgumentException("Укажите занятость и режим работы");
        }
        vacancies.create(employerId, new VacancyInput(text(input.title(), "Укажите название вакансии", 120),
                text(input.city(), "Укажите город", 80), text(input.description(), "Добавьте описание вакансии", 1500),
                input.employmentType(), input.workMode()));
        return Response.ok("DRAFT");
    }

    private Response decidePension(Request request, long adminId) {
        long id = id(request);
        var app = service.get(id);
        if (app.getReviewer().map(reviewer -> reviewer.getId() != adminId).orElse(true)) {
            return Response.error("FORBIDDEN", "Решение принимает администратор, взявший заявление на проверку");
        }
        return request.action().equals("PENSION_APPROVE")
                ? Response.ok(service.approve(id).getId())
                : Response.ok(service.reject(id, text(request.reason(), "Укажите причину отказа", 500)).getId());
    }

    private static String text(String value, String missing, int limit) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(missing);
        String clean = value.strip();
        if (clean.length() > limit) throw new IllegalArgumentException("Максимальная длина поля — " + limit);
        return clean;
    }

    private static long id(Request request) {
        if (request.id() == null || request.id() < 1) throw new IllegalArgumentException("Выберите запись");
        return request.id();
    }

    private static PensionType pensionType(Request request) {
        if (request.pensionType() == null) throw new IllegalArgumentException("Укажите вид пенсии");
        return request.pensionType();
    }

    private Response login(Request request, Session session) {
        session.user = null;
        if (request.login() == null || request.login().isBlank()
                || request.password() == null || request.password().isBlank()) {
            return Response.error("BAD_REQUEST", "Укажите почту и пароль");
        }
        char[] password = request.password().toCharArray();
        try {
            var account = accounts.apply(request.login().strip().toLowerCase(Locale.ROOT)).orElse(null);
            if (account == null || !PasswordHashes.matches(password, account.passwordHash())) {
                return Response.error("INVALID_CREDENTIALS", "Неверная почта или пароль");
            }
            session.user = new SessionUser(account.id(), account.role());
            return Response.ok(new Identity(account.login(), account.role(), account.fullName()));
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
        if (user == null || !activeAccount.test(user.id())) {
            session.user = null;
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

    private Response employmentHistory(long userId) {
        var history = clientLoader.apply(userId).getEmployHistory();
        var records = history.getRecords().stream()
                .map(record -> new EmploymentHistoryView.Entry(record.getEmployer(), record.getPosition(),
                        record.getStartDate(), record.getEndDate().orElse(null)))
                .toList();
        return Response.ok(new EmploymentHistoryView(history.getTotalMonths(), records));
    }

    private Response summaries(List<PensApp> applications) {
        return Response.ok(applications.stream()
                .map(app -> new AppSummary(app.getId(), app.getPensionType(),
                        app.getStatus(), app.getAssignedAmount().orElse(null)))
                .toList());
    }

    private Response pensionStatistics() {
        var groups = service.findAll().stream().collect(Collectors.groupingBy(
                app -> new PensionGroup(app.getPensionType(), app.getStatus()), Collectors.counting()));
        return Response.ok(groups.entrySet().stream()
                .map(entry -> new PensionStats(entry.getKey().type(), entry.getKey().status(), entry.getValue()))
                .sorted(Comparator.comparing(PensionStats::pensionType).thenComparing(PensionStats::status))
                .toList());
    }

    private record PensionGroup(PensionType type, AppStatus status) {
    }

    private Response cases(List<PensApp> applications) {
        return Response.ok(applications.stream().map(app -> new PensionCase(app.getId(),
                app.getApplicant().getFullName(), app.getPensionType(), app.getStatus(), app.getCreatedAt(),
                app.getAssignedAmount().orElse(null), app.getRejectionReason().orElse(null))).toList());
    }

    static final class Session {
        private SessionUser user;
    }

    private record SessionUser(long id, Role role) {
    }

    record Identity(String login, Role role, String fullName) {
    }

    record Request(String action, PensionType pensionType, String login, String password, Registration registration,
                   EmploymentInput employment, VacancyInput vacancy, Long id, String reason) {
        Request(String action, PensionType pensionType, String login, String password) {
            this(action, pensionType, login, password, null, null, null, null, null);
        }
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

    record PensionCase(long id, String applicant, PensionType pensionType, AppStatus status,
                       LocalDateTime createdAt, BigDecimal assignedAmount, String rejectionReason) {
    }
}
