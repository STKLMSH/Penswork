package notification.text;

import model.PensApp;
import notification.AppNotifications;
import notification.Notifier;

import java.util.Objects;

public final class TextAppNotifications implements AppNotifications {
    private final Notifier notifier;

    public TextAppNotifications(Notifier notifier) {
        this.notifier = Objects.requireNonNull(notifier);
    }

    @Override
    public void submitted(PensApp app) {
        send(app, " принято и поставлено в очередь");
    }

    @Override
    public void reviewStarted(PensApp app) {
        send(app, " взято на проверку");
    }

    @Override
    public void approved(PensApp app) {
        String amount = app.getAssignedAmount().orElseThrow().toPlainString();
        send(app, " одобрено, размер пенсии: " + amount + " BYN");
    }

    @Override
    public void rejected(PensApp app) {
        send(app, " отклонено: " + app.getRejectionReason().orElseThrow());
    }

    @Override
    public void closed(PensApp app) {
        send(app, " закрыто");
    }

    private void send(PensApp app, String text) {
        notifier.notify(app.getApplicant(), "Заявление №" + app.getId() + text);
    }
}