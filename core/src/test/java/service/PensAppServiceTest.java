package service;

import calculator.DefaultCalculatorFactory;
import exception.ApplicationNotFoundException;
import exception.BusinessRuleException;
import model.AppStatus;
import model.Client;
import model.PensApp;
import model.PensionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repository.AppRep;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PensAppServiceTest {
    private final Client client =
            new Client(1, "test", "Тестовый клиент", "LAB30000000001");
    private final List<String> notifications = new ArrayList<>();
    private AppRep repository;
    private PensAppService service;

    @BeforeEach
    void configureService() {
        repository = mock(AppRep.class);
        service = new PensAppService(repository, new DefaultCalculatorFactory(),
                (recipient, message) -> notifications.add(message));
    }

    @Test
    void savesSubmittedApplicationAndNotifiesClient() {
        addEmployment();
        when(repository.findByApplicant(client)).thenReturn(List.of());
        when(repository.nextId()).thenReturn(10L);
        when(repository.save(any(PensApp.class))).thenAnswer(call -> call.getArgument(0));
        PensApp app = service.submit(client, PensionType.PREFERENTIAL);
        verify(repository).save(app);
        assertEquals(10L, app.getId());
        assertEquals(AppStatus.QUEUED, app.getStatus());
        assertEquals(PensionType.PREFERENTIAL, app.getPensionType());
        assertEquals(1, notifications.size());
        assertTrue(notifications.getFirst().contains("№10"));
    }

    @Test
    void rejectsSecondActiveApplication() {
        addEmployment();
        var active = new PensApp(10, client, PensionType.STANDARD);
        when(repository.findByApplicant(client)).thenReturn(List.of(active));
        assertThrows(BusinessRuleException.class,
                () -> service.submit(client, PensionType.PREFERENTIAL));
        verify(repository, never()).save(any(PensApp.class));
        assertTrue(notifications.isEmpty());
    }

    @Test
    void rejectsEmptyHistoryBeforeAccessingRepository() {
        assertThrows(BusinessRuleException.class,
                () -> service.submit(client, PensionType.STANDARD));
        verifyNoInteractions(repository);
        assertTrue(notifications.isEmpty());
    }

    @Test
    void throwsWhenApplicationIsMissing() {
        when(repository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ApplicationNotFoundException.class, () -> service.get(999L));
        verify(repository).findById(999L);
    }

    private void addEmployment() {
        client.getEmployHistory().addRecord("ООО Тест", "Инженер",
                LocalDate.of(1990, 1, 1), LocalDate.of(2010, 1, 1),
                new BigDecimal("1000.00"));
    }
}
