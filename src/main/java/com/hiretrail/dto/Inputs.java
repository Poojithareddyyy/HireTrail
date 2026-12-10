package com.hiretrail.dto;

import com.hiretrail.entity.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;

public final class Inputs {
    private Inputs() {}

    public record Registration(@NotBlank @Size(max = 100) String name,
                               @NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(min = 8, max = 72) String password) {}
    public record Login(@NotBlank @Email @Size(max = 254) String email,
                        @NotBlank @Size(max = 72) String password) {}
    public record Preferences(@Size(min = 1, max = 100) String name,
                              @Size(max = 80) String timezone, @Min(0) @Max(1000) Integer weeklyGoal) {}
    public record ApplicationForm(
        @NotBlank @Size(max = 150) String company, @NotBlank @Size(max = 150) String role,
        @NotNull Source source, @NotNull LocalDate appliedDate,
        @Size(max = 1000) String jobUrl, @Size(max = 20000) String jdText,
        @Size(max = 180) String location, @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal expectedSalary,
        @Size(max = 12000) String notes, Long resumeId,
        @Size(max = 150) String referralName, @Size(max = 200) String referralContact,
        LocalDate followUpDate, boolean allowDuplicate) {}
    public record StatusChange(@NotNull Stage status, @Size(max = 2000) String note) {}
    public record FollowUp(LocalDate date, Boolean completed) {}
    public record InterviewForm(@NotBlank @Size(max = 120) String roundName, @NotNull Instant scheduledAt,
        @NotNull InterviewMode mode, @Size(max = 1000) String meetingLinkOrLocation,
        @Size(max = 8000) String preparationNotes, @Size(max = 8000) String feedback, InterviewState state) {}
    public record InterviewUpdate(Instant scheduledAt, InterviewState state) {}
    public record QuestionForm(@NotBlank @Size(max = 120) String topic, @NotBlank @Size(max = 8000) String question,
        @Size(max = 12000) String answer, @Size(max = 8000) String improvementNotes,
        @Size(max = 8000) String feedback, @Size(max = 120) String improvementTopic) {}
    public record Capture(@NotBlank @Size(max = 20000) String text) {}
    public record CsvText(@NotBlank @Size(max = 262144) String text) {}
    public record CsvImport(@NotEmpty @Size(max = 100) java.util.List<@NotNull @jakarta.validation.Valid ApplicationForm> rows) {}
    public record ReferralForm(@NotBlank @Size(max = 150) String company,
        @NotBlank @Size(max = 150) String contactName, @Size(max = 200) String contactDetails,
        @NotNull LocalDate contactDate, LocalDate followUpDate, @Size(max = 8000) String notes) {}
    public record OfferForm(@PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal salaryAnnual,
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency, @Size(max = 180) String location,
        @Size(max = 80) String employmentType, LocalDate joiningDate, @Size(max = 8000) String notes) {}
}
