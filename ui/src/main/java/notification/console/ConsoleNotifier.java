package notification.console;

import model.User;
import notification.Notifier;

public final class ConsoleNotifier implements Notifier {

    @Override
    public void notify(User recipient, String message) {
        System.out.println("Уведомление для " + recipient.getLogin() + " " + message);
    }
}
