package es.upm.api.domain.model;

import es.upm.api.domain.model.external.UserSnapshot;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.time.LocalDate;

public record FollowUp(String task, UserSnapshot assignee, LocalDate followUpDate, LocalDate dueDate, Instant resolvedAt, Priority priority) {
    public static final Comparator<FollowUp> ORDER = Comparator.comparing(FollowUp::priority)
            .thenComparing(FollowUp::followUpDate);

    public FollowUp {
        if (priority == null) priority = Priority.NORMAL;
    }

    public Long getDaysUntilReview() {
        return resolvedAt == null ? ChronoUnit.DAYS.between(LocalDate.now(PhoneCall.OFFICE_ZONE), followUpDate) : null;
    }
}
