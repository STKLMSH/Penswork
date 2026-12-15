package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public final class Portal {
    private Portal() {
    }

    public enum EmploymentType { FULL_TIME, PART_TIME, FLEXIBLE }
    public enum WorkMode { ONSITE, REMOTE, HYBRID }
    public enum Publication { DRAFT, PENDING, PUBLISHED, HIDDEN, REJECTED }
    public enum ResponseStatus { SUBMITTED, ACCEPTED, REJECTED }

    public record Registration(String email, String firstName, String lastName, Role role,
                               String passportNumber, String organization) {
        public static final int MIN_PASSWORD_LENGTH = 12;
        public static final int MAX_PASSWORD_LENGTH = 100;
    }

    public record EmploymentInput(String employer, String position, LocalDate startDate,
                                  LocalDate endDate, BigDecimal monthlySalary) {
    }

    public record VacancyInput(String title, String city, String description,
                               EmploymentType employmentType, WorkMode workMode) {
    }

    public record Vacancy(long id, String title, String organization, String city, String description,
                          EmploymentType employmentType, WorkMode workMode, Publication publication,
                          long responses, ResponseStatus myResponse, String rejectionReason) {
    }

    public record VacancyResponse(long id, String applicant, String vacancy, ResponseStatus status) {
    }

    public record UserProfile(long id, String login, String fullName, Role role, boolean deleted) {
    }

    public record PensionStats(PensionType pensionType, AppStatus status, long count) {
    }

    public record PensionNotice(long eventId, long applicationId, AppStatus status, OffsetDateTime changedAt,
                                BigDecimal amount, String reason) {
    }

    public record Dashboard(long users, long applications, long vacancies) {
    }
}
