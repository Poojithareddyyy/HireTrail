package com.hiretrail.service;

import com.hiretrail.dto.Views;
import com.hiretrail.entity.*;
import java.time.Instant;

final class Mapping {
    private Mapping() {}

    static Views.ApplicationRow application(Application a) {
        return new Views.ApplicationRow(a.id, a.company, a.role, a.source, a.appliedDate, a.status, a.jobUrl,
            a.jdText, a.location, a.expectedSalary, a.notes, a.resume == null ? null : a.resume.getId(),
            a.resume == null ? null : a.resume.getLabel(), a.referralName, a.referralContact, a.followUpDate,
            a.followUpCompleted, a.createdAt, a.updatedAt);
    }

    static Views.History history(StatusHistory h) {
        return new Views.History(h.id, h.previousStatus, h.newStatus, h.changedAt, h.note);
    }

    static Views.InterviewRow interview(Interview i, Instant now) {
        Application a = i.application;
        return new Views.InterviewRow(i.id, a.id, a.company, a.role, i.roundName, i.scheduledAt, i.mode,
            i.meetingLinkOrLocation, i.preparationNotes, i.feedback, i.state,
            i.state == InterviewState.SCHEDULED && !i.scheduledAt.isAfter(now));
    }

    static Views.Question question(InterviewQuestion q) {
        Interview i = q.interview;
        Application a = i.application;
        return new Views.Question(q.id, i.id, a.id, a.company, a.role, i.roundName, q.topic, q.question,
            q.answer, q.improvementNotes, q.feedback, q.improvementTopic, q.createdAt);
    }

    static Views.OfferRow offer(Offer o) {
        return new Views.OfferRow(o.id, o.application.id, o.application.company, o.application.role,
            o.salaryAnnual, o.currency, o.location, o.employmentType, o.joiningDate, o.notes);
    }

    static Views.ReferralRow referral(Referral r) {
        return new Views.ReferralRow(r.id, r.company, r.contactName, r.contactDetails, r.contactDate,
            r.followUpDate, r.notes);
    }

    static double rate(long count, long total) {
        return total == 0 ? 0 : Math.round(1000.0 * count / total) / 10.0;
    }
}
