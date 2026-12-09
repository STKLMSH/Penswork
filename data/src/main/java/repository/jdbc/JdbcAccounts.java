package repository.jdbc;

import model.Role;

import java.sql.SQLException;
import java.util.Optional;

public final class JdbcAccounts {
    private final Database database;

    public JdbcAccounts(Database database) {
        this.database = database;
    }

    public Optional<Account> findByLogin(String login) {
        try (var connection = database.open(); var query = connection.prepareStatement("""
                SELECT id, login, role_code, password_hash FROM users WHERE login = ?
                """)) {
            query.setString(1, login);
            try (var row = query.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Account(row.getLong("id"), row.getString("login"),
                        Role.valueOf(row.getString("role_code")), row.getString("password_hash")));
            }
        } catch (SQLException e) {
            throw Database.failure("не удалось прочесть учётную запись", e);
        }
    }

    public boolean setPasswordHash(String login, String hash) {
        try (var connection = database.open(); var update = connection.prepareStatement("""
                UPDATE users SET password_hash = ? WHERE login = ?
                """)) {
            update.setString(1, hash);
            update.setString(2, login);
            return update.executeUpdate() == 1;
        } catch (SQLException e) {
            throw Database.failure("не удалось сохранить хеш пароля", e);
        }
    }

    public record Account(long id, String login, Role role, String passwordHash) {
        @Override
        public String toString() {
            return "Account[id=" + id + ", login=" + login + ", role=" + role + "]";
        }
    }
}