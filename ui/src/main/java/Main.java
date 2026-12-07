import calculator.DefaultCalculatorFactory;
import model.*;
import notification.console.ConsoleNotifier;
import repository.memory.InMemoryAppRep;
import service.PensAppService;
import ui.*;
import notification.text.TextAppNotifications;

import java.util.Scanner;
import java.time.LocalDate;
import java.nio.charset.Charset;
import java.math.BigDecimal;

void main() {
    PensAppService service = new PensAppService(
            new InMemoryAppRep(),
            new DefaultCalculatorFactory(),
            new TextAppNotifications(new ConsoleNotifier(System.out::println)));

    Client client = new Client(1, "@sunboy", "Геннадий Герасимович", "3010160A001PB1");
    client.getEmployHistory().addRecord("ООО тмыв", "Продавец-консультант",
            LocalDate.of(1999, 5, 24), LocalDate.of(2009, 6, 7), new BigDecimal("1000"));
    client.getEmployHistory().addRecord("ООО Греб", "Старший продавец-консультант",
            LocalDate.of(2009, 9, 11), null,  new BigDecimal("2000.00"));
    Admin admin = new Admin(100, "admin", "Владимир Владимирович");

    Charset consoleCharset = Charset.forName(
            System.getProperty("stdout.encoding", Charset.defaultCharset().name()));
    Scanner scanner = new Scanner(System.in, consoleCharset);
    new ConsoleMenu(service, client, admin, new InputReader(scanner, System.out), System.out).run();
}

