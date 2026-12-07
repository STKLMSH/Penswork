package calculator;

import model.Client;
import model.EmployHistory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class StandardCalculatorTest {
    private final StandardCalculator calculator = new StandardCalculator();

    @Test
    void rejectsHistoryBelowMinimum() {
        var forecast = calculator.calculate(history(19));
        assertFalse(forecast.eligible());
        assertEquals(19, forecast.insuranceYears());
        assertEquals(BigDecimal.ZERO, forecast.monthlyAmount());
    }

    @Test
    void usesBaseRateAtMinimum() {
        var forecast = calculator.calculate(history(20));
        assertTrue(forecast.eligible());
        assertEquals(new BigDecimal("0.55"), forecast.replacementRate());
        assertEquals(new BigDecimal("550.00"), forecast.monthlyAmount());
    }

    @ParameterizedTest
    @CsvSource({"21,0.56,560.00", "30,0.65,650.00",
            "40,0.75,750.00", "45,0.75,750.00"})
    void increasesRateUpToTheCap(int years, BigDecimal rate, BigDecimal amount) {
        var forecast = calculator.calculate(history(years));
        assertTrue(forecast.eligible());
        assertEquals(rate, forecast.replacementRate());
        assertEquals(amount, forecast.monthlyAmount());
    }

    @Test
    void rejectsNegativeMinimum() {
        assertThrows(IllegalArgumentException.class, () -> new StandardCalculator(-1));
    }

    private static EmployHistory history(int years) {
        var client = new Client(1, "test", "Тестовый клиент", "LAB30000000001");
        LocalDate start = LocalDate.of(1970, 1, 1);
        var history = client.getEmployHistory();
        history.addRecord("ООО Тест", "Инженер", start, start.plusYears(years),
                new BigDecimal("1000.00"));
        return history;
    }
}