package repository.hibernate;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;
import repository.jdbc.Database;

public final class HibernateSessions {
    private HibernateSessions() {
    }

public static SessionFactory open(Database database) {
    return new Configuration()
            .setProperty(AvailableSettings.JAKARTA_JDBC_URL, database.url())
            .setProperty(AvailableSettings.JAKARTA_JDBC_USER, database.user())
            .setProperty(AvailableSettings.JAKARTA_JDBC_PASSWORD, database.password())
            .setProperty(AvailableSettings.HBM2DDL_AUTO, "validate")
            .addAnnotatedClass(PensionAppRow.class)
            .buildSessionFactory();
    }
}
