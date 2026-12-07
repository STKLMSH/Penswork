package model;

import exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PensAppTest {
    private PensApp app;
    private final Admin admin = new Admin(2, "admin", "Тестовый администратор");

    @BeforeEach
    void createApplication() {
        var client = new Client(1, "test", "Тестовый клиент", "LAB30000000001");
        app = new PensApp(10, client, PensionType.STANDARD);
    }

    @Test
    void startsInQueue() {
        assertEquals(AppStatus.QUEUED, app.getStatus());
        assertTrue(app.getAssignedAmount().isEmpty());
    }

    @Test
    void recordsReviewerWhenReviewStarts() {
        app.startReview(admin);
        assertEquals(AppStatus.CHECK, app.getStatus());
        assertSame(admin, app.getReviewer().orElseThrow());
    }

    @Test
    void recordsAmountWhenApproved() {
        app.startReview(admin);
        app.approve(new BigDecimal("550.00"));
        assertEquals(AppStatus.APPROVED, app.getStatus());
        assertEquals(new BigDecimal("550.00"), app.getAssignedAmount().orElseThrow());
    }

    @Test
    void cannotApproveBeforeReview() {
        assertThrows(InvalidStatusTransitionException.class,
                () ->
                        app.approve(new BigDecimal("550.00")));
        assertEquals(AppStatus.QUEUED, app.getStatus());
        assertTrue(app.getAssignedAmount().isEmpty());
    }
}