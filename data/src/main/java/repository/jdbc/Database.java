package repository.jdbc;

import org.postgresql.util.PSQLException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public record Database(String url, String user, String password) {
    public Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    static boolean violates(SQLException error, String constraint) {
        return error instanceof PSQLException pg && pg.getServerErrorMessage() != null
                && constraint.equals(pg.getServerErrorMessage().getConstraint());
    }

    static IllegalStateException failure(String action, SQLException error) {
        return new IllegalStateException("БД: " + action + " (SQLSTATE "
                + error.getSQLState() + ")", error);
    }
}
