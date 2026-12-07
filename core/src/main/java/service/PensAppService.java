package service;

import calculator.CalculatorFactory;
import calculator.PensForecast;
import exception.ApplicationNotFoundException;
import exception.BusinessRuleException;
import model.Admin;
import model.Client;
import model.PensApp;
import model.PensionType;
import notification.AppNotifications;
import repository.AppRep;

import java.util.List;
import java.util.Objects;

public final class PensAppService {
    private final AppRep repository;
    private final CalculatorFactory calculatorFactory;
    private final AppNotifications notifications;

    public PensAppService(AppRep repository, CalculatorFactory calculatorFactory, AppNotifications notifications) {
        this.repository = repository;
        this.calculatorFactory = calculatorFactory;
        this.notifications = Objects.requireNonNull(notifications);
    }

    public PensForecast forecast(Client client, PensionType type) {
        return calculatorFactory.create(type).calculate(client.getEmployHistory());
    }

    public PensApp submit(Client client, PensionType type) {
        if (client.getEmployHistory().isEmpty()) {
            throw new BusinessRuleException("Трудовая книга пуста");
        }
        boolean hasActive = repository.findByApplicant(client).stream()
                .anyMatch(a -> a.getStatus().isUnderReview());
        if (hasActive) {
            throw new BusinessRuleException("Уже рассматривается другое заявление");
        }
        PensApp app = repository.save(new PensApp(repository.nextId(), client, type));
        notifications.submitted(app);
        return app;
    }

    public PensApp startReview(long appId, Admin admin) {
        PensApp app = get(appId);
        app.startReview(admin);
        repository.save(app);
        notifications.reviewStarted(app);
        return app;
    }

    public  PensApp approve(long appId) {
        PensApp app = get(appId);
        PensForecast forecast = forecast(app.getApplicant(), app.getPensionType());
        if (!forecast.eligible())
        {
            throw new BusinessRuleException("Недостаточно стажа для назначения пенсии ("
                    + forecast.insuranceYears() + " лет");
        }
        app.approve(forecast.monthlyAmount());
        repository.save(app);
        notifications.approved(app);
        return app;
    }

    public PensApp reject(long appId, String reason) {
        PensApp app = get(appId);
        app.reject(reason);
        repository.save(app);
        notifications.rejected(app);
        return app;
    }

    public PensApp close(long appId) {
        PensApp app = get(appId);
        app.close();
        repository.save(app);
        notifications.closed(app);
        return app;
    }

    public List<PensApp> findByApplicant (Client client) {
        return repository.findByApplicant(client);
    }

    public List<PensApp> findAll () {
        return repository.findAll();
    }

    public PensApp get(long appId) {
        return repository.findById(appId)
                .orElseThrow(() -> new ApplicationNotFoundException(appId));
    }
}
