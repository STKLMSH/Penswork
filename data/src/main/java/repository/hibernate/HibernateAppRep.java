package repository.hibernate;

import exception.ApplicationNotFoundException;
import exception.BusinessRuleException;
import exception.InvalidStatusTransitionException;
import jakarta.persistence.LockModeType;
import model.AppStatus;
import model.Client;
import model.PensApp;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.exception.ConstraintViolationException;
import repository.AppRep;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class HibernateAppRep implements AppRep {
    private final SessionFactory sessions;

    public HibernateAppRep(SessionFactory sessions) {
        this.sessions = sessions;
    }

    @Override
    public long nextId() {
        return sessions.fromTransaction(session -> session.createNativeQuery("""
                select nextval(pg_get_serial_sequence('pension_applications', 'id'))
                """, Long.class).getSingleResult());
    }

    @Override
    public PensApp save(PensApp app) {
        try {
            sessions.inTransaction(session -> {
                if (app.getStatus() == AppStatus.QUEUED) {
                    session.persist(new PensionAppRow(app));
                } else {
                    update(session, app);
                }
            });
            return app;
        } catch (ConstraintViolationException e) {
            if ("one_active_application".equals(e.getConstraintName())) {
                throw new BusinessRuleException("Уже рассматривается другое заявление");
            }
            throw e;
        }
    }

    private void update(Session session, PensApp app) {
        var row = session.find(PensionAppRow.class, app.getId(),
                LockModeType.PESSIMISTIC_WRITE);
        if (row == null) {
            throw new ApplicationNotFoundException(app.getId());
        }
        if (!row.status().canTransTo(app.getStatus())) {
            throw new InvalidStatusTransitionException(app.getId(), row.status(), app.getStatus());
        }
        row.apply(app);
    }

    @Override
    public Optional<PensApp> findById(long id) {
        return sessions.fromTransaction(session -> {
            var row = session.find(PensionAppRow.class, id);
            return row == null ? Optional.empty()
                    : Optional.of(session.doReturningWork(row::toModel));
        });
    }

    @Override
    public List<PensApp> findAll() {
        return sessions.fromTransaction(session -> read(session, session.createSelectionQuery(
                "from PensionApplication p order by p.id", PensionAppRow.class).list()));
    }

    @Override
    public List<PensApp> findByApplicant(Client applicant) {
        return sessions.fromTransaction(session -> read(session, session.createSelectionQuery("""
                from PensionApplication p where p.applicantId = :id order by p.id
                """, PensionAppRow.class).setParameter("id", applicant.getId()).list()));
    }

    private List<PensApp> read(Session session, List<PensionAppRow> rows) {
        return session.doReturningWork(connection -> {
            var apps = new ArrayList<PensApp>();
            for (var row : rows) {
                apps.add(row.toModel(connection));
            }
            return List.copyOf(apps);
        });
    }
}