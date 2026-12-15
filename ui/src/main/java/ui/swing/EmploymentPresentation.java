package ui.swing;

import model.EmploymentHistoryView.Entry;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

final class EmploymentPresentation {
    static final List<String> HEADERS = List.of("Работодатель", "Должность", "Начало", "Окончание");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);

    private EmploymentPresentation() {
    }

    static List<String> columns(Entry entry) {
        return List.of(entry.employer(), entry.position(), DATE.format(entry.startDate()),
                entry.endDate() == null ? "По настоящее время" : DATE.format(entry.endDate()));
    }

    static String duration(long insuranceMonths) {
        long years = insuranceMonths / 12;
        long months = insuranceMonths % 12;
        if (years == 0) {
            return count(months, "месяц", "месяца", "месяцев");
        }
        String elapsed = count(years, "год", "года", "лет");
        return months == 0 ? elapsed : elapsed + " " + count(months, "месяц", "месяца", "месяцев");
    }

    private static String count(long number, String one, String few, String many) {
        long lastTwo = number % 100;
        long last = number % 10;
        if (lastTwo >= 11 && lastTwo <= 14) {
            return number + " " + many;
        }
        return number + " " + (last == 1 ? one : last >= 2 && last <= 4 ? few : many);
    }
}
