package notification.console;

import model.User;
import notification.Notifier;
import java.util.Objects;
import java.util.function.Consumer;

public final class ConsoleNotifier implements Notifier {
    private final Consumer<String> output;

    public ConsoleNotifier(Consumer<String> output) {
        this.output = Objects.requireNonNull(output);
    }

    @Override
    public void notify(User recipient, String message) {
        output.accept("Уведомление для " + recipient.getLogin() + " " + message);
    }
}
