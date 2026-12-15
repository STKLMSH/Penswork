package repository.jdbc;

import exception.BusinessRuleException;
import model.Portal.Registration;
import model.Portal.UserProfile;
import model.Role;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcAccounts {
    private final Database database;

    public JdbcAccounts(Database database) {
        this.database = database;
    }

    public Optional<Account> findByEmail(String email) {
        try (var connection = database.open(); var query = connection.prepareStatement("""
                SELECT id, login, role_code, password_hash, full_name FROM users
                WHERE email = ? AND deleted_at IS NULL
                """)) {
            query.setString(1, email);
            try (var row = query.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Account(row.getLong("id"), row.getString("login"),
                        Role.valueOf(row.getString("role_code")), row.getString("password_hash"),
                        row.getString("full_name")));
            }
        } catch (SQLException e) {
            throw Database.failure("не удалось прочесть учётную запись", e);
        }
    }

    public boolean setPasswordHash(String login, String hash) {
        try (var connection = database.open(); var update = connection.prepareStatement("""
                UPDATE users SET password_hash = ? WHERE login = ? AND deleted_at IS NULL
                """)) {
            update.setString(1, hash);
            update.setString(2, login);
            return update.executeUpdate() == 1;
        } catch (SQLException e) {
            throw Database.failure("не удалось сохранить хеш пароля", e);
        }
    }

    public void register(Registration registration, String hash) {
        String profileSql = switch (registration.role()) {
            case CLIENT -> "INSERT INTO client_profiles (user_id, personal_number) VALUES (?, ?)";
            case EMPLOYER -> """
                    INSERT INTO employer_profiles (user_id, representative_passport_number, organization_name)
                    VALUES (?, ?, ?)
                    """;
            case ADMIN -> throw new BusinessRuleException("Эта роль недоступна при регистрации");
        };
        try (var connection = database.open()) {
            connection.setAutoCommit(false);
            try (var user = connection.prepareStatement("""
                    INSERT INTO users (login, email, full_name, role_code, password_hash)
                    VALUES (?, ?, ?, ?, ?) RETURNING id
                    """); var profile = connection.prepareStatement(profileSql)) {
                user.setString(1, registration.email());
                user.setString(2, registration.email());
                user.setString(3, registration.firstName() + " " + registration.lastName());
                user.setString(4, registration.role().name());
                user.setString(5, hash);
                try (var row = user.executeQuery()) {
                    if (!row.next()) throw new SQLException("Не удалось получить ID пользователя");
                    profile.setLong(1, row.getLong(1));
                }
                profile.setString(2, registration.passportNumber());
                    if (registration.role() == Role.EMPLOYER) {
                        profile.setString(3, registration.organization());
                    }
                profile.executeUpdate();
                connection.commit();
            } catch (SQLException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        } catch (SQLException error) {
            if (Database.violates(error, "users_login_key") || Database.violates(error, "users_email_key")) {
                throw new BusinessRuleException("Эта почта уже зарегистрирована");
            }
            if (Database.violates(error, "client_profiles_personal_number_key")) {
                throw new BusinessRuleException("Этот номер паспорта уже зарегистрирован");
            }
            throw Database.failure("не удалось зарегистрировать пользователя", error);
        }
    }

    public List<UserProfile> listProfiles() {
        try (var connection = database.open(); var statement = connection.prepareStatement("""
                SELECT id, email, full_name, role_code, deleted_at IS NOT NULL FROM users
                ORDER BY deleted_at IS NOT NULL, full_name, email
                """); var rows = statement.executeQuery()) {
            var profiles = new ArrayList<UserProfile>();
            while (rows.next()) {
                profiles.add(new UserProfile(rows.getLong(1), rows.getString(2), rows.getString(3),
                        Role.valueOf(rows.getString(4)), rows.getBoolean(5)));
            }
            return List.copyOf(profiles);
        } catch (SQLException error) {
            throw Database.failure("не удалось загрузить пользователей", error);
        }
    }

    public boolean isActive(long id) {
        try (var connection = database.open(); var query = connection.prepareStatement("""
                SELECT 1 FROM users WHERE id = ? AND deleted_at IS NULL
                """)) {
            query.setLong(1, id);
            try (var row = query.executeQuery()) {
                return row.next();
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось проверить состояние учётной записи", error);
        }
    }

    public void delete(long id) {
        try (var connection = database.open(); var update = connection.prepareStatement("""
                UPDATE users SET deleted_at = clock_timestamp(), password_hash = NULL
                WHERE id = ? AND deleted_at IS NULL AND role_code <> 'ADMIN'
                """)) {
            update.setLong(1, id);
            if (update.executeUpdate() == 0) {
                throw new BusinessRuleException("Учётную запись нельзя удалить или она уже удалена");
            }
        } catch (SQLException error) {
            throw Database.failure("не удалось удалить учётную запись", error);
        }
    }

    public record Account(long id, String login, Role role, String passwordHash, String fullName) {
        @Override
        public String toString() {
            return "Account[id=" + id + ", login=" + login + ", role=" + role + "]";
        }
    }
}
