package bootstrap;

import calculator.DefaultCalculatorFactory;
import notification.console.ConsoleNotifier;
import notification.text.TextAppNotifications;
import repository.memory.InMemoryAppRep;
import service.PensAppService;
import ui.ConsoleMenu;
import ui.InputReader;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.util.Scanner;

public final class ConsoleApp {
    private ConsoleApp() {
    }

    public static ConsoleMenu create(InputStream in, PrintStream out, Charset charset) {
        var repository = new InMemoryAppRep();
        var notifier = new ConsoleNotifier(out::println);
        var notifications = new TextAppNotifications(notifier);
        var service = new PensAppService(repository, new DefaultCalculatorFactory(), notifications);
        var users = DemoUsers.create();
        var input = new InputReader(new Scanner(in, charset), out);
        return new ConsoleMenu(service, users.client(), users.admin(), input, out);
    }
}