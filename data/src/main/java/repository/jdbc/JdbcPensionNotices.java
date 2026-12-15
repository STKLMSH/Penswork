package repository.jdbc;

import model.AppStatus;
import model.Portal.PensionNotice;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public final class JdbcPensionNotices {
    private final Database database;

    public JdbcPensionNotices(Database database) {
        this.database = database;
    }

    public List<Long> pending() {
        try (var connection = database.open(); var query = connection.prepareStatement("""
                SELECT id FROM application_status_history
                WHERE status IN ('APPROVED', 'REJECTED') AND notice_published_at IS NULL
                ORDER BY id LIMIT 32
                """); var rows = query.executeQuery()) {
            var result = new ArrayList<Long>();
            while (rows.next()) result.add(rows.getLong(1));
            return List.copyOf(result);
        } catch (SQLException error) {
            throw Database.failure("не удалось загрузить события для Kafka", error);
        }
    }

    public void published(long eventId) {
        try (var connection = database.open(); var update = connection.prepareStatement("""
                UPDATE application_status_history SET notice_published_at = clock_timestamp() WHERE id = ?
                """)) {
            update.setLong(1, eventId);
            update.executeUpdate();
        } catch (SQLException error) {
            throw Database.failure("не удалось отметить отправленное событие", error);
        }
    }

    public void receive(long eventId) {
        try (var connection = database.open(); var insert = connection.prepareStatement("""
                INSERT INTO pension_notices (event_id)
                SELECT id FROM application_status_history
                WHERE id = ? AND status IN ('APPROVED', 'REJECTED')
                ON CONFLICT (event_id) DO NOTHING
                """)) {
            insert.setLong(1, eventId);
            insert.executeUpdate();
        } catch (SQLException error) {
            throw Database.failure("не удалось сохранить уведомление", error);
        }
    }

    public List<PensionNotice> forApplicant(long userId, boolean deliveredOnly) {
        String received = deliveredOnly ? "JOIN pension_notices n ON n.event_id = h.id " : "";
        try (var connection = database.open(); var query = connection.prepareStatement("""
                SELECT h.id, p.id, h.status, h.changed_at, p.assigned_amount, p.rejection_reason
                FROM application_status_history h JOIN pension_applications p ON p.id = h.application_id
                """ + received + """
                WHERE p.applicant_id = ? AND h.status IN ('APPROVED', 'REJECTED')
                ORDER BY h.id DESC LIMIT 100
                """)) {
            query.setLong(1, userId);
            try (var rows = query.executeQuery()) {
                var notices = new ArrayList<PensionNotice>();
                while (rows.next()) {
                    notices.add(new PensionNotice(rows.getLong(1), rows.getLong(2),
                            AppStatus.valueOf(rows.getString(3)), rows.getObject(4, OffsetDateTime.class),
                            rows.getBigDecimal(5), rows.getString(6)));
                }
                return List.copyOf(notices);
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось загрузить уведомления", error);
        }
    }
}
