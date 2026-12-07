package data;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

public record EmploymentRecordData(
        int id,
        String employer,
        String position,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal monthlySalary) {

    public EmploymentRecordData {
        if (id <= 0) {
            throw new IllegalArgumentException("ID должен быть положительным");
        }
        employer = text(employer, "Работодатель");
        position = text(position, "Должность");
        Objects.requireNonNull(startDate, "Требуется дата начала");
        if (endDate != null && !endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Дата окончания должна быть позже начала");
        }
        monthlySalary = salary(monthlySalary);
    }

    private static String text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + ": требуется непустое значение");
        }
        return value.strip();
    }

    static BigDecimal salary(BigDecimal value) {
        if (value == null || value.compareTo(new BigDecimal("0.01")) < 0
                || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "Оклад должен быть от 0.01 BYN");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}