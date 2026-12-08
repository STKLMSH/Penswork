package repository.jdbc;

import exception.ApplicationNotFoundException;
import exception.BusinessRuleException;
import exception.InvalidStatusTransitionException;
import model.AppStatus;
import model.Client;
import model.PensApp;
import model.PensionType;
import repository.AppRep;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcAppRep implements AppRep {
    private static final String SELECT = """
            SELECT id, applicant_id, reviewer_id, pension_type,
                   created_at, status, assigned_amount, rejection_reason
            FROM pension_applications
            """;

    private final Database database;
    public JdbcAppRep(Database database) {
        this.database = database;
    }

    @Override
    public long nextId() {
        try (var connection = database.open();
             var query = connection.createStatement();
             var row = query.executeQuery("""
                     SELECT nextval(pg_get_serial_sequence('pension_applications', 'id'))
                     """)) {
            row.next();
            return row.getLong(1);
        } catch (SQLException e) {
            throw Database.failure("не удалось получить номер заявления", e);
        }
    }

    @Override
    public PensApp save(PensApp app) {
        try (var connection = database.open()) {
            connection.setAutoCommit(false);
            try {
                if (app.getStatus() == AppStatus.QUEUED) {
                    insert(connection, app);
                } else {
                    update(connection, app);
                }
                connection.commit();
                return app;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            if (Database.violates(e, "one_active_application")) {
                throw new BusinessRuleException("Уже рассматривается другое заявление");
            }
            throw Database.failure("не удалось сохранить заявление", e);
        }
    }

    private void insert(Connection connection, PensApp app) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO pension_applications
                    (id, applicant_id, pension_type, created_at, status)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            insert.setLong(1, app.getId());
            insert.setLong(2, app.getApplicant().getId());
            insert.setString(3, app.getPensionType().name());
            insert.setObject(4, app.getCreatedAt());
            insert.setString(5, app.getStatus().name());
            insert.executeUpdate();
        }
    }

    private void update(Connection connection, PensApp app) throws SQLException {
        AppStatus current;
        try (var lock = connection.prepareStatement("""
                SELECT status FROM pension_applications WHERE id = ? FOR UPDATE
                """)) {
            lock.setLong(1, app.getId());
            try (var row = lock.executeQuery()) {
                if (!row.next()) {
                    throw new ApplicationNotFoundException(app.getId());
                }
                current = AppStatus.valueOf(row.getString(1));
            }
        }
        if (!current.canTransTo(app.getStatus())) {
            throw new InvalidStatusTransitionException(app.getId(), current, app.getStatus());
        }

        try (var update = connection.prepareStatement("""
                UPDATE pension_applications
                SET status = ?, reviewer_id = ?, assigned_amount = ?, rejection_reason = ?
                WHERE id = ?
                """)) {
            update.setString(1, app.getStatus().name());
            update.setObject(2, app.getReviewer().map(admin -> admin.getId()).orElse(null));
            update.setBigDecimal(3, app.getAssignedAmount().orElse(null));
            update.setString(4, app.getRejectionReason().orElse(null));
            update.setLong(5, app.getId());
            update.executeUpdate();
        }
    }

    @Override
    public Optional<PensApp> findById(long id) {
        return find("WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public List<PensApp> findAll() {
        return find("", null);
    }

    @Override
    public List<PensApp> findByApplicant(Client applicant) {
        return find("WHERE applicant_id = ?", applicant.getId());
    }

    private List<PensApp> find(String filter, Long id) {
        try (var connection = database.open();
             var query = connection.prepareStatement(SELECT + filter + " ORDER BY id")) {
            if (id != null) {
                query.setLong(1, id);
            }
            var result = new ArrayList<PensApp>();
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    result.add(read(connection, rows));
                }
            }
            return List.copyOf(result);
        } catch (SQLException e) {
            throw Database.failure("не удалось прочитать заявления", e);
        }
    }

    private PensApp read(Connection connection, ResultSet row) throws SQLException {
        var client = JdbcPeople.readClient(connection, row.getLong("applicant_id"));
        var reviewerId = row.getObject("reviewer_id", Long.class);
        var reviewer = reviewerId == null ? null : JdbcPeople.readAdmin(connection, reviewerId);
        return PensApp.restore(row.getLong("id"), client,
                PensionType.valueOf(row.getString("pension_type")),
                row.getObject("created_at", LocalDateTime.class),
                AppStatus.valueOf(row.getString("status")), reviewer,
                row.getBigDecimal("assigned_amount"), row.getString("rejection_reason"));
    }
}