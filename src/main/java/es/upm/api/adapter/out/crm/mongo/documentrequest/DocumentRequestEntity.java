package es.upm.api.adapter.out.crm.mongo.documentrequest;

import es.upm.api.domain.model.DocumentRequest;
import es.upm.api.domain.model.FollowUp;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.UUID;

@Document
public record DocumentRequestEntity(String id, String documentName, String requestedFrom, Instant requestedAt,
                             UserSnapshot customer, EngagementSnapshot engagement, FollowUp followUp) {
    static DocumentRequestEntity from(DocumentRequest request) {
        return new DocumentRequestEntity(request.id().toString(), request.documentName(), request.requestedFrom(), request.requestedAt(),
                request.customer(), request.engagement(), request.followUp());
    }

    DocumentRequest toDomain() {
        return new DocumentRequest(UUID.fromString(id), documentName, requestedFrom, requestedAt, customer, engagement, followUp);
    }
}
