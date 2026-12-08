package repository.hibernate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import model.AppStatus;
import model.PensApp;
import model.PensionType;
import repository.jdbc.JdbcPeople;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

@Entity(name = "PensionApplication")
@Table(name = "pension_applications")
class PensionAppRow {
    @Id
    private long id;

    @Column(name = "applicant_id", nullable = false)
    private long applicantId;

    @Column(name = "reviewer_id")
    private Long reviewerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "pension_type", nullable = false, columnDefinition = "text")
    private PensionType pensionType;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "text")
    private AppStatus status;

    @Column(name = "assigned_amount", precision = 14, scale = 2)
    private BigDecimal assignedAmount;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    protected PensionAppRow() {
    }
    PensionAppRow(PensApp app) {
        id = app.getId();
        applicantId = app.getApplicant().getId();
        pensionType = app.getPensionType();
        createdAt = app.getCreatedAt();
        apply(app);
    }
    AppStatus status() {
        return status;
    }
    void apply(PensApp app) {
        status = app.getStatus();
        reviewerId = app.getReviewer().map(admin -> admin.getId()).orElse(null);
        assignedAmount = app.getAssignedAmount().orElse(null);
        rejectionReason = app.getRejectionReason().orElse(null);
    }
    PensApp toModel(Connection connection) throws SQLException {
        var client = JdbcPeople.readClient(connection, applicantId);
        var reviewer = reviewerId == null ? null : JdbcPeople.readAdmin(connection, reviewerId);
        return PensApp.restore(id, client, pensionType, createdAt, status, reviewer, assignedAmount, rejectionReason);
    }
}