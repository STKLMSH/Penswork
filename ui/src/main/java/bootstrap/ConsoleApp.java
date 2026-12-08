package bootstrap;

import calculator.DefaultCalculatorFactory;
import model.EmployRecord;
import notification.console.ConsoleNotifier;
import notification.text.TextAppNotifications;
import repository.AppRep;
import repository.jdbc.Database;
import repository.jdbc.JdbcAppRep;
import repository.jdbc.JdbcPeople;
import repository.memory.InMemoryAppRep;
import service.PensAppService;
import ui.ConsoleMenu;
import ui.InputReader;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.util.Scanner;
import java.util.function.Consumer;

public final class ConsoleApp {
    private ConsoleApp() {
    }

    public static ConsoleMenu create(InputStream in, PrintStream out, Charset charset) {
        String url = System.getenv("PENSWORK_DB_URL");
        AppRep repository;
        DemoUsers users;
        Consumer<EmployRecord> employmentStore;
        if (url == null || url.isBlank()) {
            repository = new InMemoryAppRep();
            users = DemoUsers.create();
            employmentStore = record -> {};
        }
        else {
            var database = new Database(url, required("PENSWORK_DB_USER"),
                    required("PENSWORK_DB_PASSWORD"));
            var people = new JdbcPeople(database);
            users = new DemoUsers(people.loadClient(1), people.loadAdmin(100));
            repository = new JdbcAppRep(database);
            employmentStore = record -> people.addEmployment(users.client(), record);
        }
        var notifier = new ConsoleNotifier(out::println);
        var notifications = new TextAppNotifications(notifier);
        var service = new PensAppService(repository, new DefaultCalculatorFactory(), notifications);
        var input = new InputReader(new Scanner(in, charset), out);
        return new ConsoleMenu(service, users.client(), users.admin(), input, out, employmentStore);
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Задай переменную " + key);
        }
        return value;
    }
}