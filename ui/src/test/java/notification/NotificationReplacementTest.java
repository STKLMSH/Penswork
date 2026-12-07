package notification;

import calculator.DefaultCalculatorFactory;
import model.Admin;
import model.AppStatus;
import model.Client;
import model.PensApp;
import model.PensionType;
import notification.console.ConsoleNotifier;
import notification.text.TextAppNotifications;
import org.junit.jupiter.api.Test;
import repository.memory.InMemoryAppRep;
import service.PensAppService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationReplacementTest {
    @Test
    void approvesWithConsoleAndRecordingNotifier() {
        var console = new ArrayList<String>();
        var normal = approveUsing(new ConsoleNotifier(console::add));

        var received = new ArrayList<String>();
        Notifier recorder = (recipient, message) ->
                received.add(recipient.getLogin() + ": " + message);
        var recorded = approveUsing(recorder);

        assertApproved(normal);
        assertApproved(recorded);
        var messages = List.of(
                "Заявление №1 принято и поставлено в очередь",
                "Заявление №1 взято на проверку",
                "Заявление №1 одобрено, размер пенсии: 550.00 BYN");
        assertEquals(messages.stream()
                .map(m -> "Уведомление для demo " + m).toList(), console);
        assertEquals(messages.stream().map(m -> "demo: " + m).toList(), received);
    }

    private PensApp approveUsing(Notifier notifier) {
        var repository = new InMemoryAppRep();
        var service = new PensAppService(repository, new DefaultCalculatorFactory(),
                new TextAppNotifications(notifier));
        var client = new Client(1, "demo", "Тестовый клиент", "DEMO0000000001");
        client.getEmployHistory().addRecord("Demo", "Инженер",
                LocalDate.of(1990, 1, 1), LocalDate.of(2010, 1, 1),
                new BigDecimal("1000.00"));
        var admin = new Admin(2, "admin", "Тестовый администратор");

        var app = service.submit(client, PensionType.STANDARD);
        service.startReview(app.getId(), admin);
        service.approve(app.getId());
        return repository.findById(app.getId()).orElseThrow();
    }

    private void assertApproved(PensApp app) {
        assertEquals(AppStatus.APPROVED, app.getStatus());
        assertEquals(new BigDecimal("550.00"), app.getAssignedAmount().orElseThrow());
    }
}