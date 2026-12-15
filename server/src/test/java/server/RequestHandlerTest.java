package server;

import calculator.DefaultCalculatorFactory;
import model.Client;
import model.EmploymentHistoryView;
import model.PensionType;
import model.Role;
import notification.text.TextAppNotifications;
import org.junit.jupiter.api.Test;
import repository.jdbc.JdbcAccounts.Account;
import repository.jdbc.Database;
import repository.jdbc.JdbcAccounts;
import repository.jdbc.JdbcPeople;
import repository.jdbc.JdbcVacancies;
import repository.memory.InMemoryAppRep;
import server.RequestHandler.Request;
import server.RequestHandler.Session;
import service.PensAppService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RequestHandlerTest {
    private static final String PASSWORD = "test-password-123";

    @Test
    void checksRoleAndKeepsIdentityInsideOneSession() {
        var first = client(1, "client-one", "AA000000000001");
        var second = client(2, "client-two", "AA000000000002");
        var people = Map.of(1L, first, 2L, second);
        var service = new PensAppService(new InMemoryAppRep(), new DefaultCalculatorFactory(),
                new TextAppNotifications((recipient, message) -> {
                }));

        long firstApp = service.submit(first, PensionType.STANDARD).getId();
        service.submit(second, PensionType.STANDARD);

        String hash = PasswordHashes.create(PASSWORD.toCharArray());
        var accounts = Map.of(
                "client-one", new Account(1, "client-one", Role.CLIENT, hash, "client-one"),
                "admin", new Account(3, "admin", Role.ADMIN, hash, "admin"),
                "employer", new Account(4, "employer", Role.EMPLOYER, hash, "employer"));
        var handler = testHandler(service, login -> Optional.ofNullable(accounts.get(login)),
                people::get);
        var clientSession = new Session();
        var otherSession = new Session();
        assertEquals("AUTH_REQUIRED", handler.handle(action("APPLICATIONS"), clientSession).code());
        assertEquals("INVALID_CREDENTIALS", handler.handle(login("client-one", "wrong"), clientSession).code());
        assertEquals(new RequestHandler.Identity("client-one", Role.CLIENT, "client-one"),
                handler.handle(login("client-one", PASSWORD), clientSession).data());
        var ownApps = (List<?>) handler.handle(action("APPLICATIONS"), clientSession).data();
        assertEquals(1, ownApps.size());
        assertEquals(firstApp, ((RequestHandler.AppSummary) ownApps.getFirst()).id());
        assertEquals("FORBIDDEN", handler.handle(action("ADMIN_APPLICATIONS"), clientSession).code());
        assertEquals("AUTH_REQUIRED", handler.handle(action("APPLICATIONS"), otherSession).code());

        assertEquals(new RequestHandler.Identity("admin", Role.ADMIN, "admin"),
                handler.handle(login("admin", PASSWORD), otherSession).data());
        var allApps = (List<?>) handler.handle(action("ADMIN_APPLICATIONS"), otherSession).data();
        assertEquals(2, allApps.size());
        assertEquals(new RequestHandler.Identity("employer", Role.EMPLOYER, "employer"),
                handler.handle(login("employer", PASSWORD), otherSession).data());
        assertEquals("FORBIDDEN", handler.handle(action("ADMIN_APPLICATIONS"), otherSession).code());
        handler.handle(action("LOGOUT"), clientSession);
        assertEquals("AUTH_REQUIRED", handler.handle(action("APPLICATIONS"), clientSession).code());
    }

    @Test
    void employmentHistoryBelongsToTheAuthenticatedClient() {
        var first = client(1, "client-one", "AA000000000001");
        var second = new Client(2, "client-two", "Второй соискатель", "AA000000000002");
        var start = LocalDate.of(2020, 7, 1);
        second.getEmployHistory().addRecord("Вторая организация", "Инженер", start, null, new BigDecimal("2000"));
        var people = Map.of(1L, first, 2L, second);
        var service = new PensAppService(new InMemoryAppRep(), new DefaultCalculatorFactory(),
                new TextAppNotifications((recipient, message) -> {}));
        String hash = PasswordHashes.create(PASSWORD.toCharArray());
        var accounts = Map.of(
                "client-one", new Account(1, "client-one", Role.CLIENT, hash, "client-one"),
                "client-two", new Account(2, "client-two", Role.CLIENT, hash, "client-two"),
                "admin", new Account(3, "admin", Role.ADMIN, hash, "admin"),
                "employer", new Account(4, "employer", Role.EMPLOYER, hash, "employer"));
        var handler = testHandler(service, name -> Optional.ofNullable(accounts.get(name)), people::get);
        var session = new Session();
        var request = action("EMPLOYMENT_HISTORY");

        assertEquals("AUTH_REQUIRED", handler.handle(request, session).code());
        handler.handle(login("client-one", PASSWORD), session);
        var firstHistory = (EmploymentHistoryView) handler.handle(request, session).data();
        assertEquals(360, firstHistory.insuranceMonths());
        assertEquals(List.of(new EmploymentHistoryView.Entry("Работодатель", "Должность",
                LocalDate.of(1990, 1, 1), LocalDate.of(2020, 1, 1))), firstHistory.records());

        handler.handle(login("client-two", PASSWORD), session);
        var secondHistory = (EmploymentHistoryView) handler.handle(request, session).data();
        assertEquals(List.of(new EmploymentHistoryView.Entry("Вторая организация", "Инженер", start, null)),
                secondHistory.records());

        handler.handle(login("admin", PASSWORD), session);
        assertEquals("FORBIDDEN", handler.handle(request, session).code());
        handler.handle(login("employer", PASSWORD), session);
        assertEquals("FORBIDDEN", handler.handle(request, session).code());
    }

    @Test
    void usesDifferentSaltForEachPasswordHash() {
        char[] password = PASSWORD.toCharArray();
        assertNotEquals(PasswordHashes.create(password), PasswordHashes.create(password));
    }

    private Client client(long id, String login, String personalNumber) {
        var client = new Client(id, login, "Тестовый пользователь", personalNumber);
        client.getEmployHistory().addRecord("Работодатель", "Должность", LocalDate.of(1990, 1, 1),
                LocalDate.of(2020, 1, 1), new BigDecimal("1000.00"));
        return client;
    }

    private Request action(String name) {
        return new Request(name, null, null, null);
    }

    private Request login(String name, String password) {
        return new Request("LOGIN", null, name, password);
    }

    static RequestHandler testHandler(PensAppService service, Function<String, Optional<Account>> accounts,
                                      LongFunction<Client> clientLoader) {
        var database = new Database("jdbc:postgresql://127.0.0.1:1/penswork", "unused", "unused");
        return new RequestHandler(service, accounts, clientLoader, new JdbcAccounts(database),
                new JdbcPeople(database), new JdbcVacancies(database), id -> List.of(), id -> true);
    }
}
