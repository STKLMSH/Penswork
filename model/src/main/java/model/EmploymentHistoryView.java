package model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record EmploymentHistoryView(long insuranceMonths, List<Entry> records) {
    public EmploymentHistoryView {
        if (insuranceMonths < 0) {
            throw new IllegalArgumentException("Страховой стаж не может быть отрицательным");
        }
        records = List.copyOf(records);
    }

    public record Entry(String employer, String position, LocalDate startDate, LocalDate endDate) {
        public Entry {
            Objects.requireNonNull(employer);
            Objects.requireNonNull(position);
            Objects.requireNonNull(startDate);
        }
    }
}
