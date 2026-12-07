package notification;

import model.PensApp;

public interface AppNotifications {
    void submitted(PensApp app);
    void reviewStarted(PensApp app);
    void approved(PensApp app);
    void rejected(PensApp app);
    void closed(PensApp app);
}
