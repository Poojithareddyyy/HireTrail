package com.hiretrail.dto;

import com.hiretrail.entity.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;

public final class Views {
    private Views() {}

    public record User(long id, String name, String email, String timezone, Integer weeklyGoal) {}
    public record Token(String token, String tokenType, long expiresIn) {}
    public record ApplicationRow(long id, String company, String role, Source source, LocalDate appliedDate,
        Stage status, String jobUrl, String jdText, String location, BigDecimal expectedSalary, String notes,
        Long resumeId, String resumeLabel, String referralName, String referralContact, LocalDate followUpDate,
        boolean followUpCompleted, Instant createdAt, Instant updatedAt) {}
    public record History(long id, Stage previousStatus, Stage newStatus, Instant changedAt, String note) {}
    public record ApplicationDetail(ApplicationRow application, List<History> history, List<InterviewRow> interviews) {}
    public record InterviewRow(long id, long applicationId, String company, String role, String roundName,
        Instant scheduledAt, InterviewMode mode, String meetingLinkOrLocation, String preparationNotes,
        String feedback, InterviewState state, boolean needsReview) {}
    public record Question(long id, long interviewId, long applicationId, String company, String role,
        String roundName, String topic, String question, String answer, String improvementNotes,
        String feedback, String improvementTopic, Instant createdAt) {}
    public record ResumeRow(long id, String label, String originalFilename, long sizeBytes, Instant createdAt,
        LocalDate versionDate, long usageCount, long everShortlisted, double shortlistRate) {}
    public record ReferralRow(long id, String company, String contactName, String contactDetails,
        LocalDate contactDate, LocalDate followUpDate, String notes) {}
    public record OfferRow(long id, long applicationId, String company, String role, BigDecimal salaryAnnual,
        String currency, String location, String employmentType, LocalDate joiningDate, String notes) {}
    public record PageResult<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PageResult<T> from(Page<T> page) {
            return new PageResult<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
        }
    }
    public record Rate(double shortlist, double interview, double offer) {}
    public record Breakdown(String label, long total, long everShortlisted, long interviewed,
                            long offersReceived, Rate rates) {}
    public record Week(LocalDate start, long total) {}
    public record Stagnant(ApplicationRow application, long days, int threshold) {}
    public record Goal(LocalDate weekStart, long completed, Integer target) {}
    public record ActionCenter(LocalDate today, List<ApplicationRow> overdue, List<ApplicationRow> dueToday,
        List<ApplicationRow> planned, List<InterviewRow> upcomingInterviews, List<Stagnant> stagnant, Goal weeklyGoal) {}
    public record Dashboard(long total, Map<Stage, Long> currentStatusCounts, long everShortlisted,
        long interviewed, long offersReceived, long rejected, Rate rates, List<Breakdown> sourceBreakdown,
        long upcomingCount, List<InterviewRow> upcomingInterviews, List<ApplicationRow> recentApplications,
        ActionCenter actionCenter) {}
    public record Analytics(long total, Map<Stage, Long> currentStatusCounts, long everShortlisted,
        long interviewed, long offersReceived, long rejected, Rate rates, List<Breakdown> sourceBreakdown,
        List<Breakdown> resumeBreakdown, List<Week> weeklyTrend, Double averageResponseDays,
        long responseSampleSize, Map<String, Long> lastStageBeforeRejection) {}
    public record CapturePreview(String company, String role, Stage status, LocalDate interviewDate,
        LocalTime interviewTime, Source source, Map<String, String> indicators) {}
    public record CsvRow(int row, Inputs.ApplicationForm application, List<String> errors, boolean duplicate) {}
    public record CsvPreview(List<CsvRow> rows) {}
}
