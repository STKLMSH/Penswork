package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public final class EmployHistory {
    private final List<EmployRecord> records = new ArrayList<>();

    EmployHistory(){
    }

    public EmployRecord addRecord(String employer, String position,
                                  LocalDate startDate, LocalDate endDate,
                                  BigDecimal monthlySalary) {
        return addRecord(employer, position, startDate, endDate, monthlySalary, record -> {});
    }

    public EmployRecord addRecord(String employer, String position,
                                  LocalDate startDate, LocalDate endDate,
                                  BigDecimal monthlySalary, Consumer<EmployRecord> store) {
        EmployRecord record = new EmployRecord(employer, position, startDate, endDate, monthlySalary);
        records.stream()
                .filter(record::overlaps)
                .findFirst()
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Период пересекается с записью: " + existing);
                });
        store.accept(record);
        records.add(record);
        records.sort((a, b) -> a.getStartDate().compareTo(b.getStartDate()));
        return record;
    }

    public List<EmployRecord> getRecords() {
        return Collections.unmodifiableList(records);
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public long getTotalMonths() {
        return records.stream()
                .mapToLong(EmployRecord::getMonthsWorked)
                .sum();
    }

    public int getTotalYears() {
        return (int) (getTotalMonths() / 12);
    }

    public BigDecimal getAverageMonthlySalary() {
        long totalMonths = getTotalMonths();
        if (totalMonths == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal weightedSum = records.stream()
                .map(r -> r.getMonthlySalary()
                        .multiply(BigDecimal.valueOf(r.getMonthsWorked())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return weightedSum.divide(BigDecimal.valueOf(totalMonths), 2, RoundingMode.HALF_UP);
    }
}
