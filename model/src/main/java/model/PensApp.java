package model;

import exception.InvalidStatusTransitionException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.Objects;
import model.metadata.*;

@Card(title = "Пенсионное заявление")
public final class PensApp {
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final long id;
    private final Client applicant;
    private final PensionType pensionType;
    private final LocalDateTime createdAt;
    private AppStatus status = AppStatus.QUEUED;
    private Admin reviewer;
    private BigDecimal assignedAmount;
    private String rejectionReason;

    public PensApp(long id, Client applicant, PensionType pensionType) {
        this(id, applicant, pensionType, LocalDateTime.now());
    }

    private PensApp(long id, Client applicant, PensionType pensionType,
                    LocalDateTime createdAt) {
        if (applicant == null) {
            throw new IllegalArgumentException("Не указан заявитель!");
        }
        if (pensionType == null) {
            throw new IllegalArgumentException("Не указан вид пенсии!");
        }
        this.id = id;
        this.applicant = applicant;
        this.pensionType = pensionType;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public static PensApp restore(long id, Client applicant, PensionType pensionType,
                                  LocalDateTime createdAt, AppStatus status, Admin reviewer,
                                  BigDecimal amount, String reason) {
        var app = new PensApp(id, applicant, pensionType, createdAt);
        app.status = Objects.requireNonNull(status);
        app.reviewer = reviewer;
        app.assignedAmount = amount;
        app.rejectionReason = reason;
        return app;
    }

    public void startReview(Admin admin) {
        if (admin == null) {
            throw new IllegalArgumentException("Не указан администратор!");
        }
        changeStatus(AppStatus.CHECK);
        this.reviewer = admin;
    }

    public void approve(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Размер пенсии не должен быть ниже нуля!");
        }
        changeStatus(AppStatus.APPROVED);
        this.assignedAmount = amount;
    }

    public void reject(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Укажите причину отказа");
        }
        changeStatus(AppStatus.REJECTED);
        this.rejectionReason = reason.trim();
    }

    public void close() {
        changeStatus(AppStatus.CLOSED);
    }

    private void changeStatus(AppStatus target) {
        if (!status.canTransTo(target)) {
            throw new InvalidStatusTransitionException(id, status, target);
        }
        status = target;
    }

    public long getId() {
        return id;
    }

    public Client getApplicant() {
        return applicant;
    }

    public PensionType getPensionType() { return pensionType; }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @CardField(label = "Статус", order = 1)
    public AppStatus getStatus() {
        return status;
    }

    public Optional<Admin> getReviewer() {
        return Optional.ofNullable(reviewer);
    }

    @CardField(label = "Пенсия", order = 2)
    public Optional<BigDecimal> getAssignedAmount() {
        return Optional.ofNullable(assignedAmount);
    }

    public Optional<String> getRejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder()
                .append("Заявление №").append(id)
                .append(" от ").append(createdAt.format(DATE_TIME_FORMATTER))
                .append(" ").append(applicant.getFullName())
                .append(" ").append(status.getTitle())
                .append(" (").append(pensionType.getTitle()).append(")");
        getReviewer().ifPresent(r -> sb.append(" рассматривает: ").append(r.getFullName()));
        getAssignedAmount().ifPresent(a -> sb.append(" пенсия: ").
                append(a.toPlainString()).append(" BYN"));
        getRejectionReason().ifPresent(r -> sb.append(" причина отказа: ").append(r));
        return sb.toString();
    }
}

