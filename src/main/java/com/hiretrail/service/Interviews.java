package com.hiretrail.service;

import com.hiretrail.dto.*;
import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.repository.*;
import com.hiretrail.util.Text;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Interviews {
    private final InterviewRepository interviews;
    private final QuestionRepository questions;
    private final Applications applications;

    public Interviews(InterviewRepository interviews, QuestionRepository questions, Applications applications) {
        this.interviews = interviews;
        this.questions = questions;
        this.applications = applications;
    }

    public List<Views.InterviewRow> all(long userId) {
        return rows(interviews.findByApplicationUserIdOrderByScheduledAtAscIdAsc(userId));
    }

    public List<Views.InterviewRow> upcoming(long userId) {
        return rows(interviews.findByApplicationUserIdAndStateAndScheduledAtAfterOrderByScheduledAtAscIdAsc(
            userId, InterviewState.SCHEDULED, Instant.now()));
    }

    public List<Views.InterviewRow> byApplication(long userId, long appId) {
        applications.get(userId, appId);
        return rows(interviews.findByApplicationIdAndApplicationUserIdOrderByScheduledAtAscIdAsc(appId, userId));
    }

    private List<Views.InterviewRow> rows(List<Interview> values) {
        Instant now = Instant.now();
        return values.stream().map(i -> Mapping.interview(i, now)).toList();
    }

    public Views.InterviewRow detail(long userId, long id) {
        return Mapping.interview(get(userId, id), Instant.now());
    }

    @Transactional
    public Views.InterviewRow create(long userId, long appId, Inputs.InterviewForm form) {
        Interview i = new Interview();
        i.application = applications.lock(userId, appId);
        i.state = InterviewState.SCHEDULED;
        apply(i, form);
        return Mapping.interview(interviews.save(i), Instant.now());
    }

    @Transactional
    public Views.InterviewRow update(long userId, long id, Inputs.InterviewForm form) {
        Interview i = lock(userId, id);
        apply(i, form);
        return Mapping.interview(i, Instant.now());
    }

    @Transactional
    public Views.InterviewRow patch(long userId, long id, Inputs.InterviewUpdate form) {
        Interview i = lock(userId, id);
        if (form.scheduledAt() == null && form.state() == null) throw Problem.field("state", "Choose a date or state.");
        if (form.scheduledAt() != null) {
            validateTime(form.scheduledAt());
            i.scheduledAt = form.scheduledAt();
            i.state = InterviewState.SCHEDULED;
        }
        if (form.state() != null) i.state = form.state();
        return Mapping.interview(i, Instant.now());
    }

    private void apply(Interview i, Inputs.InterviewForm form) {
        validateTime(form.scheduledAt());
        i.roundName = form.roundName().strip();
        i.scheduledAt = form.scheduledAt();
        i.mode = form.mode();
        i.meetingLinkOrLocation = Text.clean(form.meetingLinkOrLocation());
        i.preparationNotes = Text.clean(form.preparationNotes());
        i.feedback = Text.clean(form.feedback());
        if (form.state() != null) i.state = form.state();
    }

    private void validateTime(Instant time) {
        if (time.isBefore(Instant.parse("1900-01-01T00:00:00Z")) || !time.isBefore(Instant.parse("3000-01-01T00:00:00Z"))) {
            throw Problem.field("scheduledAt", "Use a date between 1900 and 2999.");
        }
    }

    @Transactional
    public void delete(long userId, long id) { interviews.delete(lock(userId, id)); }

    public List<Views.Question> search(long userId, Long interviewId, String q, String topic) {
        if (interviewId != null) get(userId, interviewId);
        return questions.search(userId, interviewId, Text.clean(q) == null ? null : Text.like(q),
            Text.clean(topic) == null ? null : Text.like(topic)).stream().map(Mapping::question).toList();
    }

    @Transactional
    public Views.Question createQuestion(long userId, long id, Inputs.QuestionForm form) {
        Interview i = lock(userId, id);
        if (i.state != InterviewState.COMPLETED) throw Problem.conflict("Complete the interview before adding questions.");
        InterviewQuestion q = new InterviewQuestion();
        q.interview = i;
        q.createdAt = Instant.now();
        apply(q, form);
        return Mapping.question(questions.save(q));
    }

    @Transactional
    public Views.Question updateQuestion(long userId, long id, Inputs.QuestionForm form) {
        var q = questions.findByIdAndInterviewApplicationUserId(id, userId).orElseThrow(Problem::missing);
        lock(userId, q.interview.getId());
        apply(q, form);
        return Mapping.question(q);
    }

    @Transactional
    public void deleteQuestion(long userId, long id) {
        var q = questions.findByIdAndInterviewApplicationUserId(id, userId).orElseThrow(Problem::missing);
        lock(userId, q.interview.getId());
        questions.delete(q);
    }

    private void apply(InterviewQuestion q, Inputs.QuestionForm form) {
        q.topic = form.topic().strip();
        q.question = form.question().strip();
        q.answer = Text.clean(form.answer());
        q.improvementNotes = Text.clean(form.improvementNotes());
        q.feedback = Text.clean(form.feedback());
        q.improvementTopic = Text.clean(form.improvementTopic());
    }

    private Interview get(long userId, long id) {
        return interviews.findByIdAndApplicationUserId(id, userId).orElseThrow(Problem::missing);
    }

    private Interview lock(long userId, long id) {
        long appId = interviews.parentId(id, userId).orElseThrow(Problem::missing);
        applications.lock(userId, appId);
        return interviews.lockOwned(id, userId).orElseThrow(Problem::missing);
    }
}
