package calculator;

import model.EmployHistory;
import model.EmployRecord;
import model.PensionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

public record ForecastTimeline(PensForecast current, List<Point> past, List<Point> fixedSalary,
                               List<Point> risingSalary) {
    private static final BigDecimal ANNUAL_RAISE = new BigDecimal("1.05");
    private static final int YEARS = 5;

    public static ForecastTimeline calculate(EmployHistory history, PensionType type, LocalDate today) {
        BiFunction<Integer, BigDecimal, PensForecast> estimate = switch (type) {
            case STANDARD -> new StandardCalculator()::calculate;
            case PREFERENTIAL -> new PreferentialCalculator()::calculate;
        };
        var records = history.getRecords();
        var base = at(records, today);
        var current = base.forecast(estimate);
        if (records.isEmpty()) {
            return new ForecastTimeline(current, List.of(), List.of(), List.of());
        }
        var past = new ArrayList<Point>();
        for (int year = -YEARS; year < 0; year++) {
            var snapshot = at(records, today.plusYears(year));
            if (snapshot.months() > 0) {
                past.add(new Point(year, snapshot.forecast(estimate).monthlyAmount()));
            }
        }
        var salary = records.getLast().getMonthlySalary();
        return new ForecastTimeline(current, List.copyOf(past),
                future(base, salary, BigDecimal.ONE, current, estimate),
                future(base, salary, ANNUAL_RAISE, current, estimate));
    }

    private static Earnings at(List<EmployRecord> records, LocalDate date) {
        long totalMonths = 0;
        BigDecimal totalPay = BigDecimal.ZERO;
        for (var entry : records) {
            LocalDate end = entry.getEndDate().filter(value -> value.isBefore(date)).orElse(date);
            long months = Math.max(0, ChronoUnit.MONTHS.between(entry.getStartDate(), end));
            totalMonths += months;
            totalPay = totalPay.add(entry.getMonthlySalary().multiply(BigDecimal.valueOf(months)));
        }
        return new Earnings(totalMonths, totalPay);
    }

    private static List<Point> future(Earnings base, BigDecimal salary, BigDecimal multiplier,
                                      PensForecast current,
                                      BiFunction<Integer, BigDecimal, PensForecast> estimate) {
        var points = new ArrayList<>(List.of(new Point(0, current.monthlyAmount())));
        for (int year = 1; year <= YEARS; year++) {
            salary = salary.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
            base = new Earnings(base.months() + 12, base.totalPay().add(salary.multiply(BigDecimal.valueOf(12))));
            points.add(new Point(year, base.forecast(estimate).monthlyAmount()));
        }
        return List.copyOf(points);
    }

    public record Point(int offset, BigDecimal amount) {
    }

    private record Earnings(long months, BigDecimal totalPay) {
        PensForecast forecast(BiFunction<Integer, BigDecimal, PensForecast> estimate) {
            BigDecimal average = months == 0 ? BigDecimal.ZERO
                    : totalPay.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
            return estimate.apply((int) (months / 12), average);
        }
    }
}
