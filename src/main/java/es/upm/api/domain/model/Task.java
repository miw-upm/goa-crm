package es.upm.api.domain.model;

import es.upm.api.domain.model.external.UserSnapshot;

import es.upm.api.domain.model.external.EngagementSnapshot;
import java.util.UUID;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.time.LocalDate;

public record Task(UUID id, String type, String description, Priority priority, UserSnapshot assignee,
                   Instant createdAt, LocalDate reviewDate, LocalDate dueDate, Instant resolvedAt,
                   UserSnapshot customer, EngagementSnapshot engagement) {
    public static final Comparator<Task> ORDER = Comparator.comparing(Task::priority)
            .thenComparing(Task::reviewDate).thenComparing(Task::id);

    public Task {
        if (priority == null) priority = Priority.NORMAL;
    }

    public Long getDaysUntilReview() {
        return resolvedAt == null ? ChronoUnit.DAYS.between(LocalDate.now(PhoneCall.OFFICE_ZONE), reviewDate) : null;
    }
}
