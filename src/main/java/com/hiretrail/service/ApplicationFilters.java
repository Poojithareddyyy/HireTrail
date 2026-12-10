package com.hiretrail.service;

import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.util.Text;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.domain.Specification;

public final class ApplicationFilters {
    private ApplicationFilters() {}

    public static void dates(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw Problem.field("to", "The end date must be on or after the start date.");
        }
    }

    static Specification<Application> owned(long userId, String q, Stage stage, Source source,
            LocalDate from, LocalDate to, String metric) {
        dates(from, to);
        return (app, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            filters.add(cb.equal(app.get("user").get("id"), userId));
            if (Text.clean(q) != null) {
                String pattern = Text.like(q);
                filters.add(cb.or(cb.like(cb.lower(app.get("company")), pattern, '!'),
                    cb.like(cb.lower(app.get("role")), pattern, '!')));
            }
            if (stage != null) filters.add(cb.equal(app.get("status"), stage));
            if (source != null) filters.add(cb.equal(app.get("source"), source));
            if (from != null) filters.add(cb.greaterThanOrEqualTo(app.get("appliedDate"), from));
            if (to != null) filters.add(cb.lessThanOrEqualTo(app.get("appliedDate"), to));
            if ("shortlisted".equals(metric) || "offers".equals(metric)) {
                var sub = query.subquery(Integer.class);
                var h = sub.from(StatusHistory.class);
                var stages = "shortlisted".equals(metric) ? List.of(Stage.SHORTLISTED)
                    : List.of(Stage.OFFER_RECEIVED, Stage.ACCEPTED);
                sub.select(cb.literal(1)).where(cb.equal(h.get("application"), app), h.get("newStatus").in(stages));
                filters.add(cb.exists(sub));
            }
            if ("interviewed".equals(metric)) {
                var sub = query.subquery(Integer.class);
                var i = sub.from(Interview.class);
                sub.select(cb.literal(1)).where(cb.equal(i.get("application"), app),
                    cb.equal(i.get("state"), InterviewState.COMPLETED));
                filters.add(cb.exists(sub));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
    }
}
