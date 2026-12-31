package es.upm.api.adapter.out.crm.mongo.worktask;

import es.upm.api.domain.model.Priority;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Document
public record TaskEntity(String id, String type, String description, Priority priority, String assigneeId,
                         Instant createdAt, LocalDate reviewDate, LocalDate dueDate, Instant resolvedAt,
                         String customerId, String engagementId, String folder) {
    public TaskEntity(Task task) {
        this(task.id().toString(), task.type(), task.description(), task.priority(), task.assignee().getId().toString(),
                task.createdAt(), task.reviewDate(), task.dueDate(), task.resolvedAt(),
                task.customer() == null ? null : task.customer().getId().toString(),
                task.engagement() == null ? null : task.engagement().getId().toString(), task.folder());
    }

    public Task toDomain() {
        return new Task(UUID.fromString(id), type, description, priority,
                UserSnapshot.builder().id(UUID.fromString(assigneeId)).build(), createdAt, reviewDate, dueDate, resolvedAt,
                customerId == null ? null : UserSnapshot.builder().id(UUID.fromString(customerId)).build(),
                engagementId == null ? null : EngagementSnapshot.builder().id(UUID.fromString(engagementId)).build(), folder);
    }
}
