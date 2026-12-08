package repository.jdbc;

import model.Admin;
import model.Client;
import model.EmployRecord;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

public final class JdbcPeople {
    private final Database database;

    public JdbcPeople(Database database) {
        this.database = database;
    }

    public Client loadClient(long id) {
        try (var connection = database.open()) {
            return readClient(connection, id);
        }
        catch (SQLException e) {
            throw Database.failure("не удалось загрузить клиента", e);
        }
    }

    public Admin loadAdmin(long id) {
        try (var connection = database.open()) {
            return readAdmin(connection, id);
        }
        catch (SQLException e) {
            throw Database.failure("не удалось загрузить администратора", e);
        }
    }

    public static Client readClient(Connection connection, long id) throws SQLException {
        var sql = """
                    SELECT u.login, u.full_name, p.personal_number
                    FROM users u JOIN client_profiles p ON p.user_id = u.id
                    WHERE u.id = ? AND u.role_code = 'CLIENT'
                  """;
        Client client;
        try (var query = connection.prepareStatement(sql)) {
            query.setLong(1, id);
            try (var row = query.executeQuery()) {
                if (!row.next()) {
                    throw new IllegalStateException("Клиент не найден: " + id);
                }
                client =
                        new Client(id, row.getString(1), row.getString(2), row.getString(3));
            }
        }

        try (var query = connection.prepareStatement("""
                SELECT employer, position, start_date, end_date, monthly_salary
                FROM employment_records WHERE client_id = ? ORDER BY start_date
                """)) {
            query.setLong(1, id);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    client.getEmployHistory().addRecord(rows.getString(1), rows.getString(2),
                            rows.getObject(3, LocalDate.class), rows.getObject(4, LocalDate.class),
                            rows.getBigDecimal(5));
                }
            }
        }
        return client;
    }

    public static Admin readAdmin(Connection connection, long id) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT login, full_name FROM users WHERE id = ? AND role_code = 'ADMIN'
                """)) {
            query.setLong(1, id);
            try (var row = query.executeQuery()) {
                if (!row.next()) {
                    throw new IllegalStateException("Администратор не найден: " + id);
                }
                return new Admin(id, row.getString(1), row.getString(2));
            }
        }
    }

    public void addEmployment(Client client, EmployRecord record) {
        try (var connection = database.open();
             var insert = connection.prepareStatement("""
                     INSERT INTO employment_records
                         (client_id, employer, position, start_date, end_date, monthly_salary)
                     VALUES (?, ?, ?, ?, ?, ?)
                     """)) {
            insert.setLong(1, client.getId());
            insert.setString(2, record.getEmployer());
            insert.setString(3, record.getPosition());
            insert.setObject(4, record.getStartDate());
            insert.setObject(5, record.getEndDate().orElse(null));
            insert.setBigDecimal(6, record.getMonthlySalary());
            insert.executeUpdate();
        } catch (SQLException e) {
            if (Database.violates(e, "employment_no_overlap")) {
                throw new IllegalArgumentException("Период работы пересекается с сохранённой записью");
            }
            throw Database.failure("не удалось сохранить стаж", e);
        }
    }
}