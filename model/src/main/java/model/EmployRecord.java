package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import model.metadata.*;

@Card(title = "Трудовая запись")
public final class EmployRecord {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final String employer;
    private final String position;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final BigDecimal monthlySalary;

    EmployRecord(String employer, String position,
                     LocalDate startDate, LocalDate endDate,
                     BigDecimal monthlySalary) {
        if (employer == null || employer.isBlank()) {
            throw new IllegalArgumentException("Не указан работадатель!");
        }
        if (position == null || position.isBlank()) {
            throw new IllegalArgumentException("Не указана должность!");
        }
        if (startDate == null) {
            throw new IllegalArgumentException("Не указана дата приема!");
        }
        if (startDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Дата приема введена неверно!");
        }
        if (endDate != null && !endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Дата увольнения должны быть позже даты приема!");
        }
        if (monthlySalary == null || monthlySalary.signum() <= 0) {
            throw new IllegalArgumentException("Заработок не должен уходить в минус!");
        }
        this.employer = employer.trim();
        this.position = position.trim();
        this.startDate = startDate;
        this.endDate = endDate;
        this.monthlySalary = monthlySalary.setScale(2, RoundingMode.HALF_UP);
    }

    public long getMonthsWorked() {
        return ChronoUnit.MONTHS.between(startDate, effectiveEndDate());
    }

    boolean overlaps(EmployRecord other) {
        return !startDate.isAfter(other.effectiveEndDate()) && !other.startDate.isAfter(effectiveEndDate());
    }

    private LocalDate effectiveEndDate() {
        return endDate != null ? endDate : LocalDate.now();
    }

    @CardField(label = "Работодатель", order = 1)
    public String getEmployer() {
        return employer;
    }

    @CardField(label = "Должность", order = 2)
    public String getPosition() {
        return position;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    @CardField(label = "Дата увольнения", order = 3)
    public Optional<LocalDate> getEndDate() {
        return Optional.ofNullable(endDate);
    }

    @CardField(label = "Оклад", order = 4)
    public BigDecimal getMonthlySalary() {
        return monthlySalary;
    }

    @Override
    public  String toString() {
        String end = endDate != null ? endDate.format(DATE_FORMAT) : "по н.в.";
        return String.format("%s - %s, %s - %s, %s BYN/мес.",
                employer, position, startDate.format(DATE_FORMAT), end, monthlySalary.toPlainString());
    }
}
