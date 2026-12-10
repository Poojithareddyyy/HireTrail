package com.hiretrail.service;

import com.hiretrail.dto.Views;
import com.hiretrail.entity.*;
import com.hiretrail.repository.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Insights {
    private final ApplicationRepository applications;
    private final HistoryRepository history;
    private final InterviewRepository rounds;
    private final ResumeRepository resumes;
    private final Accounts accounts;

    public Insights(ApplicationRepository applications, HistoryRepository history, InterviewRepository rounds,
                    ResumeRepository resumes, Accounts accounts) {
        this.applications = applications;
        this.history = history;
        this.rounds = rounds;
        this.resumes = resumes;
        this.accounts = accounts;
    }

    public Views.Dashboard dashboard(long userId, LocalDate from, LocalDate to, Source source) {
        Snapshot s = snapshot(userId);
        List<Application> cohort = cohort(s, from, to, source);
        Views.Breakdown b = breakdown("All applications", cohort, s);
        Views.ActionCenter center = actions(s);
        return new Views.Dashboard(b.total(), pipeline(cohort), b.everShortlisted(), b.interviewed(),
            b.offersReceived(), rejected(cohort), b.rates(), sources(cohort, s), center.upcomingInterviews().size(),
            center.upcomingInterviews().stream().limit(5).toList(),
            cohort.stream().limit(5).map(Mapping::application).toList(), center);
    }

    public Views.Analytics analytics(long userId, LocalDate from, LocalDate to, Source source) {
        Snapshot s = snapshot(userId);
        List<Application> cohort = cohort(s, from, to, source);
        Views.Breakdown b = breakdown("All applications", cohort, s);
        Map<String, Long> beforeRejection = new TreeMap<>();
        LongSummaryStatistics responses = new LongSummaryStatistics();
        for (Application app : cohort) {
            List<StatusHistory> trail = s.history().getOrDefault(app.id, List.of());
            trail.stream().filter(h -> h.newStatus != Stage.APPLIED).findFirst().ifPresent(h -> {
                Instant started = app.appliedDate.atStartOfDay(s.zone()).toInstant();
                if (!h.changedAt.isBefore(started)) responses.accept(Duration.between(started, h.changedAt).toSeconds());
            });
            if (app.status == Stage.REJECTED) {
                trail.stream().filter(h -> h.newStatus == Stage.REJECTED).reduce((a, last) -> last)
                    .ifPresent(h -> beforeRejection.merge(h.previousStatus == null
                        ? "NOT_RECORDED" : h.previousStatus.name(), 1L, Long::sum));
            }
        }
        List<Views.Breakdown> resumeBreakdown = resumes.findAllByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
            .map(r -> breakdown(r.label, cohort.stream().filter(a -> a.resume != null && r.id.equals(a.resume.getId()))
                .toList(), s)).toList();
        return new Views.Analytics(b.total(), pipeline(cohort), b.everShortlisted(), b.interviewed(),
            b.offersReceived(), rejected(cohort), b.rates(), sources(cohort, s), resumeBreakdown,
            trend(cohort, s.today(), from, to), responses.getCount() == 0 ? null
                : Math.round(responses.getAverage() / 864.0) / 100.0, responses.getCount(), beforeRejection);
    }

    public Views.ActionCenter actionCenter(long userId) { return actions(snapshot(userId)); }

    private Views.ActionCenter actions(Snapshot s) {
        var pending = s.apps().stream().filter(a -> a.status.active() && a.followUpDate != null && !a.followUpCompleted)
            .sorted(Comparator.comparing(a -> a.followUpDate)).toList();
        List<Views.Stagnant> stagnant = s.apps().stream().filter(a -> a.status.active()).map(a -> {
            List<StatusHistory> entries = s.history().getOrDefault(a.id, List.of());
            Instant last = entries.isEmpty() ? a.createdAt : entries.getLast().changedAt;
            long days = Duration.between(last, s.now()).toDays();
            return new Views.Stagnant(Mapping.application(a), days, days >= 30 ? 30 : days >= 15 ? 15 : 7);
        }).filter(row -> row.days() >= 7).sorted(Comparator.comparingLong(Views.Stagnant::days).reversed()).toList();
        List<Views.InterviewRow> upcoming = s.interviews().stream().filter(i -> i.state == InterviewState.SCHEDULED
            && i.scheduledAt.isAfter(s.now())).map(i -> Mapping.interview(i, s.now())).toList();
        LocalDate start = monday(s.today());
        long count = s.apps().stream().filter(a -> !a.appliedDate.isBefore(start) && a.appliedDate.isBefore(start.plusWeeks(1))).count();
        return new Views.ActionCenter(s.today(),
            pending.stream().filter(a -> a.followUpDate.isBefore(s.today())).map(Mapping::application).toList(),
            pending.stream().filter(a -> a.followUpDate.equals(s.today())).map(Mapping::application).toList(),
            pending.stream().filter(a -> a.followUpDate.isAfter(s.today())).map(Mapping::application).toList(),
            upcoming, stagnant, new Views.Goal(start, count, s.user().weeklyGoal()));
    }

    private Snapshot snapshot(long userId) {
        Views.User user = accounts.get(userId);
        ZoneId zone = ZoneId.of(user.timezone());
        Instant now = Instant.now();
        List<Application> apps = applications.findAllByUserIdOrderByUpdatedAtDescIdDesc(userId);
        List<Interview> allRounds = rounds.findByApplicationUserIdOrderByScheduledAtAscIdAsc(userId);
        Map<Long, List<StatusHistory>> byApp = history.findByApplicationUserIdOrderByChangedAtAscIdAsc(userId)
            .stream().collect(Collectors.groupingBy(h -> h.application.getId()));
        Set<Long> completed = allRounds.stream().filter(i -> i.state == InterviewState.COMPLETED)
            .map(i -> i.application.getId()).collect(Collectors.toSet());
        return new Snapshot(user, zone, now, LocalDate.ofInstant(now, zone), apps, allRounds, byApp, completed);
    }

    private List<Application> cohort(Snapshot s, LocalDate from, LocalDate to, Source source) {
        ApplicationFilters.dates(from, to);
        return s.apps().stream().filter(a -> (from == null || !a.appliedDate.isBefore(from))
            && (to == null || !a.appliedDate.isAfter(to)) && (source == null || a.source == source)).toList();
    }

    private Map<Stage, Long> pipeline(List<Application> cohort) {
        Map<Stage, Long> counts = new EnumMap<>(Stage.class);
        for (Stage stage : Stage.values()) counts.put(stage, 0L);
        cohort.forEach(a -> counts.merge(a.status, 1L, Long::sum));
        return counts;
    }

    private long rejected(List<Application> cohort) {
        return cohort.stream().filter(a -> a.status == Stage.REJECTED).count();
    }

    private List<Views.Breakdown> sources(List<Application> cohort, Snapshot s) {
        return Arrays.stream(Source.values()).map(source -> breakdown(source.name(),
            cohort.stream().filter(a -> a.source == source).toList(), s)).toList();
    }

    private Views.Breakdown breakdown(String label, List<Application> list, Snapshot s) {
        long shortlisted = list.stream().filter(a -> ever(s, a.id, Stage.SHORTLISTED)).count();
        long interviewed = list.stream().filter(a -> s.completed().contains(a.id)).count();
        long offered = list.stream().filter(a -> ever(s, a.id, Stage.OFFER_RECEIVED, Stage.ACCEPTED)).count();
        long total = list.size();
        return new Views.Breakdown(label, total, shortlisted, interviewed, offered,
            new Views.Rate(Mapping.rate(shortlisted, total), Mapping.rate(interviewed, total), Mapping.rate(offered, total)));
    }

    private boolean ever(Snapshot s, long id, Stage... stages) {
        List<Stage> matching = Arrays.asList(stages);
        return s.history().getOrDefault(id, List.of()).stream().anyMatch(h -> matching.contains(h.newStatus));
    }

    private List<Views.Week> trend(List<Application> cohort, LocalDate today, LocalDate from, LocalDate to) {
        Map<LocalDate, Long> counts = cohort.stream().map(a -> monday(a.appliedDate))
            .collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()));
        LocalDate last = monday(to == null ? today : to);
        if (from != null && last.isBefore(monday(from))) return List.of();
        LocalDate first = from == null ? last.minusWeeks(7) : monday(from);
        if (from == null && !counts.isEmpty() && counts.keySet().iterator().next().isBefore(first)) {
            first = counts.keySet().iterator().next();
        }
        List<Views.Week> weeks = new ArrayList<>();
        for (LocalDate date = first; !date.isAfter(last); date = date.plusWeeks(1)) {
            weeks.add(new Views.Week(date, counts.getOrDefault(date, 0L)));
        }
        return weeks;
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private record Snapshot(Views.User user, ZoneId zone, Instant now, LocalDate today,
        List<Application> apps, List<Interview> interviews, Map<Long, List<StatusHistory>> history, Set<Long> completed) {}
}
