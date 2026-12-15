package repository.jdbc;

import exception.BusinessRuleException;
import model.Portal.*;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class JdbcVacancies {
    private static final String VACANCY_COLUMNS = """
            SELECT v.id, v.title, p.organization_name, v.city, v.description, v.employment_type,
                   v.work_mode, v.publication_status,
                   (SELECT count(*) FROM vacancy_applications r WHERE r.vacancy_id = v.id), v.rejection_reason,
            """;
    private final Database database;

    public JdbcVacancies(Database database) {
        this.database = database;
    }

    public List<Vacancy> available(long applicantId) {
        return list(VACANCY_COLUMNS + """
                a.status
                FROM vacancies v JOIN employer_profiles p ON p.user_id = v.employer_id
                JOIN users u ON u.id = v.employer_id AND u.deleted_at IS NULL
                LEFT JOIN vacancy_applications a ON a.vacancy_id = v.id AND a.applicant_id = ?
                WHERE v.publication_status = 'PUBLISHED' ORDER BY v.id DESC
                """, applicantId);
    }

    public List<Vacancy> owned(long employerId) {
        return list(VACANCY_COLUMNS + """
                NULL
                FROM vacancies v JOIN employer_profiles p ON p.user_id = v.employer_id
                WHERE v.employer_id = ? ORDER BY v.id DESC
                """, employerId);
    }

    public List<Vacancy> forModeration() {
        return list(VACANCY_COLUMNS + """
                NULL
                FROM vacancies v JOIN employer_profiles p ON p.user_id = v.employer_id
                JOIN users u ON u.id = v.employer_id AND u.deleted_at IS NULL
                WHERE v.publication_status = 'PENDING' ORDER BY v.id
                """, null);
    }

    private List<Vacancy> list(String sql, Long userId) {
        try (var connection = database.open(); var statement = connection.prepareStatement(sql)) {
            if (userId != null) statement.setLong(1, userId);
            try (var rows = statement.executeQuery()) {
                var result = new ArrayList<Vacancy>();
                while (rows.next()) {
                    String status = rows.getString(11);
                    result.add(new Vacancy(rows.getLong(1), rows.getString(2), rows.getString(3),
                            rows.getString(4), rows.getString(5), EmploymentType.valueOf(rows.getString(6)),
                            WorkMode.valueOf(rows.getString(7)), Publication.valueOf(rows.getString(8)),
                            rows.getLong(9), status == null ? null : ResponseStatus.valueOf(status), rows.getString(10)));
                }
                return List.copyOf(result);
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось загрузить вакансии", error);
        }
    }

    public void create(long employerId, VacancyInput input) {
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                INSERT INTO vacancies (employer_id, title, city, description, employment_type, work_mode)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            statement.setLong(1, employerId);
            statement.setString(2, input.title());
            statement.setString(3, input.city());
            statement.setString(4, input.description());
            statement.setString(5, input.employmentType().name());
            statement.setString(6, input.workMode().name());
            statement.executeUpdate();
        } catch (SQLException error) {
            throw Database.failure("не удалось создать вакансию", error);
        }
    }

    public void setPublication(long employerId, long vacancyId, boolean submitForReview) {
        var target = submitForReview ? Publication.PENDING : Publication.HIDDEN;
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                UPDATE vacancies SET publication_status = ?, rejection_reason = NULL
                WHERE id = ? AND employer_id = ? AND
                  ((? AND publication_status IN ('DRAFT', 'HIDDEN', 'REJECTED'))
                  OR (NOT ? AND publication_status IN ('PENDING', 'PUBLISHED')))
                """)) {
            statement.setString(1, target.name());
            statement.setLong(2, vacancyId);
            statement.setLong(3, employerId);
            statement.setBoolean(4, submitForReview);
            statement.setBoolean(5, submitForReview);
            if (statement.executeUpdate() == 0) {
                throw new BusinessRuleException("Вакансия недоступна или её статус уже изменился");
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось изменить статус вакансии", error);
        }
    }

    public void moderate(long vacancyId, String rejectionReason) {
        var target = rejectionReason == null ? Publication.PUBLISHED : Publication.REJECTED;
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                UPDATE vacancies v SET publication_status = ?, rejection_reason = ?
                FROM users u
                WHERE v.id = ? AND v.publication_status = 'PENDING'
                  AND u.id = v.employer_id AND u.deleted_at IS NULL
                """)) {
            statement.setString(1, target.name());
            statement.setString(2, rejectionReason);
            statement.setLong(3, vacancyId);
            if (statement.executeUpdate() == 0) {
                throw new BusinessRuleException("Вакансия больше не находится на модерации");
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось рассмотреть вакансию", error);
        }
    }

    public void apply(long applicantId, long vacancyId) {
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                INSERT INTO vacancy_applications (vacancy_id, applicant_id)
                SELECT v.id, ? FROM vacancies v
                JOIN users u ON u.id = v.employer_id AND u.deleted_at IS NULL
                WHERE v.id = ? AND v.publication_status = 'PUBLISHED'
                FOR UPDATE OF v
                ON CONFLICT (vacancy_id, applicant_id) DO NOTHING
                """)) {
            statement.setLong(1, applicantId);
            statement.setLong(2, vacancyId);
            if (statement.executeUpdate() == 0) {
                throw new BusinessRuleException("Вакансия недоступна или вы уже откликнулись");
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось отправить отклик", error);
        }
    }

    public List<VacancyResponse> responses(long employerId) {
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                SELECT a.id, u.full_name, v.title, a.status FROM vacancy_applications a
                JOIN vacancies v ON v.id = a.vacancy_id
                JOIN users u ON u.id = a.applicant_id
                WHERE v.employer_id = ? ORDER BY a.id DESC
                """)) {
            statement.setLong(1, employerId);
            try (var rows = statement.executeQuery()) {
                var result = new ArrayList<VacancyResponse>();
                while (rows.next()) {
                    result.add(new VacancyResponse(rows.getLong(1), rows.getString(2), rows.getString(3),
                            ResponseStatus.valueOf(rows.getString(4))));
                }
                return List.copyOf(result);
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось загрузить отклики", error);
        }
    }

    public void decide(long employerId, long responseId, boolean accepted) {
        var status = accepted ? ResponseStatus.ACCEPTED : ResponseStatus.REJECTED;
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                UPDATE vacancy_applications a SET status = ?, decided_at = clock_timestamp()
                FROM vacancies v
                WHERE a.vacancy_id = v.id AND v.employer_id = ?
                  AND a.id = ? AND a.status = 'SUBMITTED'
                """)) {
            statement.setString(1, status.name());
            statement.setLong(2, employerId);
            statement.setLong(3, responseId);
            if (statement.executeUpdate() == 0) {
                throw new BusinessRuleException("Отклик недоступен или уже рассмотрен");
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось рассмотреть отклик", error);
        }
    }

    public Dashboard dashboard() {
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                SELECT (SELECT count(*) FROM users WHERE deleted_at IS NULL),
                       (SELECT count(*) FROM pension_applications),
                       (SELECT count(*) FROM vacancies)
                """); var row = statement.executeQuery()) {
            if (!row.next()) throw new SQLException("Сводка не получена");
            return new Dashboard(row.getLong(1), row.getLong(2), row.getLong(3));
        } catch (SQLException error) {
            throw Database.failure("не удалось получить сводку", error);
        }
    }
}
