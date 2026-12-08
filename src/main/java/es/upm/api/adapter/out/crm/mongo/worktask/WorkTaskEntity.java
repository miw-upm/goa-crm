package es.upm.api.adapter.out.crm.mongo.worktask;

import es.upm.api.domain.model.WorkTask;
import es.upm.api.domain.model.FollowUp;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.UUID;

@Document("documentRequestEntity")
public record WorkTaskEntity(String id, String type, String documentName, String requestedFrom, Instant requestedAt,
                             UserSnapshot customer, EngagementSnapshot engagement, FollowUp followUp) {
    static WorkTaskEntity from(WorkTask request) {
        return new WorkTaskEntity(request.id().toString(), request.type(), request.documentName(), request.requestedFrom(), request.createdAt(),
                request.customer(), request.engagement(), request.followUp());
    }

    WorkTask toDomain() {
        return new WorkTask(UUID.fromString(id), type == null ? "Documento" : type, documentName, requestedFrom, requestedAt, customer, engagement, followUp);
    }
}
