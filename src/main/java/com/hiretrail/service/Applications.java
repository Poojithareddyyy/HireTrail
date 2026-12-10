package com.hiretrail.service;

import com.hiretrail.dto.*;
import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.repository.*;
import com.hiretrail.util.Text;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Applications {
    private final ApplicationRepository applications;
    private final AccountRepository accounts;
    private final ResumeRepository resumes;
    private final HistoryRepository history;
    private final InterviewRepository interviews;

    public Applications(ApplicationRepository applications, AccountRepository accounts, ResumeRepository resumes,
                        HistoryRepository history, InterviewRepository interviews) {
        this.applications = applications;
        this.accounts = accounts;
        this.resumes = resumes;
        this.history = history;
        this.interviews = interviews;
    }

    @Transactional(readOnly = true)
    public Views.PageResult<Views.ApplicationRow> list(long userId, String q, Stage stage, Source source,
            LocalDate from, LocalDate to, String metric, String sort, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw Problem.field("page", "Use a nonnegative page and a size from 1 to 100.");
        if (metric != null && !List.of("shortlisted", "offers", "interviewed").contains(metric)) {
            throw Problem.field("metric", "Select a supported historical metric.");
        }
        Sort sorting = Sort.by(Sort.Direction.DESC, "applied".equals(sort) ? "appliedDate" : "updatedAt", "id");
        var spec = ApplicationFilters.owned(userId, q, stage, source, from, to, metric);
        return Views.PageResult.from(applications.findAll(spec, PageRequest.of(page, size, sorting)).map(Mapping::application));
    }

    @Transactional(readOnly = true)
    public Views.ApplicationDetail detail(long userId, long id) {
        Application a = get(userId, id);
        Instant now = Instant.now();
        return new Views.ApplicationDetail(Mapping.application(a), timeline(userId, id),
            interviews.findByApplicationIdAndApplicationUserIdOrderByScheduledAtAscIdAsc(id, userId)
                .stream().map(i -> Mapping.interview(i, now)).toList());
    }

    @Transactional(readOnly = true)
    public List<Views.History> timeline(long userId, long id) {
        get(userId, id);
        return history.findByApplicationIdAndApplicationUserIdOrderByChangedAtAscIdAsc(id, userId)
            .stream().map(Mapping::history).toList();
    }

    @Transactional
    public Views.ApplicationRow create(long userId, Inputs.ApplicationForm data) {
        Account owner = accounts.lockById(userId).orElseThrow(Problem::missing);
        Application a = new Application();
        a.user = owner;
        apply(userId, a, data);
        a.createdAt = Instant.now();
        a.updatedAt = a.createdAt;
        a.status = Stage.APPLIED;
        applications.save(a);
        append(a, null, null);
        return Mapping.application(a);
    }

    @Transactional
    public Views.ApplicationRow update(long userId, long id, Inputs.ApplicationForm data) {
        accounts.lockById(userId).orElseThrow(Problem::missing);
        Application a = lock(userId, id);
        apply(userId, a, data);
        a.updatedAt = Instant.now();
        return Mapping.application(a);
    }

    private void apply(long userId, Application a, Inputs.ApplicationForm form) {
        LocalDate today = LocalDate.now(ZoneId.of(accounts.findById(userId).orElseThrow(Problem::missing).timezone));
        validateDate(form.appliedDate(), today);
        boolean identityChanged = a.id == null || !Objects.equals(a.appliedDate, form.appliedDate())
            || !Text.normalized(a.company).equals(Text.normalized(form.company()))
            || !Text.normalized(a.role).equals(Text.normalized(form.role()));
        if (!form.allowDuplicate() && identityChanged && duplicate(userId, form, a.id)) {
            throw Problem.conflict("An application with this company, role and applied date already exists.");
        }
        a.resume = form.resumeId() == null ? null : resumes.lockOwned(form.resumeId(), userId).orElseThrow(Problem::missing);
        a.company = form.company().strip();
        a.role = form.role().strip();
        a.source = form.source();
        a.appliedDate = form.appliedDate();
        a.jobUrl = Text.webUrl(form.jobUrl());
        a.jdText = Text.clean(form.jdText());
        a.location = Text.clean(form.location());
        a.expectedSalary = form.expectedSalary();
        a.notes = Text.clean(form.notes());
        a.referralName = Text.clean(form.referralName());
        a.referralContact = Text.clean(form.referralContact());
        if (!Objects.equals(a.followUpDate, form.followUpDate())) a.followUpCompleted = false;
        a.followUpDate = form.followUpDate();
    }

    static void validateDate(LocalDate value, LocalDate today) {
        if (value.isAfter(today) || value.getYear() < 1900) {
            throw Problem.field("appliedDate", "Use an applied date from 1900 through today in your time zone.");
        }
    }

    boolean duplicate(long userId, Inputs.ApplicationForm data, Long excludeId) {
        String company = Text.normalized(data.company());
        String role = Text.normalized(data.role());
        return applications.findByUserIdAndAppliedDate(userId, data.appliedDate()).stream()
            .anyMatch(a -> !a.id.equals(excludeId) && company.equals(Text.normalized(a.company))
                && role.equals(Text.normalized(a.role)));
    }

    @Transactional
    public Views.ApplicationRow changeStatus(long userId, long id, Inputs.StatusChange change) {
        Application a = lock(userId, id);
        if (a.status != change.status()) {
            Stage previous = a.status;
            a.status = change.status();
            a.updatedAt = Instant.now();
            append(a, previous, change.note());
        }
        return Mapping.application(a);
    }

    private void append(Application a, Stage previous, String note) {
        StatusHistory entry = new StatusHistory();
        entry.application = a;
        entry.previousStatus = previous;
        entry.newStatus = a.status;
        entry.changedAt = a.updatedAt;
        entry.note = Text.clean(note);
        history.save(entry);
    }

    @Transactional
    public Views.ApplicationRow followUp(long userId, long id, Inputs.FollowUp form) {
        Application a = lock(userId, id);
        if (form.date() == null && form.completed() == null) {
            throw Problem.field("date", "Enter a follow-up date or choose completion.");
        }
        if (form.date() != null) {
            a.followUpDate = form.date();
            a.followUpCompleted = false;
        }
        if (form.completed() != null) {
            if (a.followUpDate == null) throw Problem.field("date", "Set a follow-up date first.");
            a.followUpCompleted = form.completed();
        }
        a.updatedAt = Instant.now();
        return Mapping.application(a);
    }

    @Transactional
    public void delete(long userId, long id) { applications.delete(lock(userId, id)); }

    Application get(long userId, long id) {
        return applications.findByIdAndUserId(id, userId).orElseThrow(Problem::missing);
    }

    Application lock(long userId, long id) {
        return applications.lockOwned(id, userId).orElseThrow(Problem::missing);
    }
}
