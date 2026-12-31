package es.upm.api.adapter.out.crm.mongo.customerdocument;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document
public record CustomerDocumentEntity(@Id String id, String customerId, String engagementId, String title, String summary,
                                     String folder, String fileReference, Instant createdAt, String createdById) {
    public CustomerDocumentEntity(CustomerDocument document) {
        this(document.id().toString(), document.customer().getId().toString(),
                document.engagement() == null ? null : document.engagement().getId().toString(), document.title(),
                document.summary(), document.folder(), document.fileReference(), document.createdAt(), document.createdBy().getId().toString());
    }

    public CustomerDocument toDomain() {
        var engagement = engagementId == null ? null : EngagementSnapshot.builder().id(UUID.fromString(engagementId)).build();
        return new CustomerDocument(UUID.fromString(id), user(customerId), engagement, title, summary,
                folder, fileReference, createdAt, user(createdById));
    }

    private static UserSnapshot user(String id) {
        return UserSnapshot.builder().id(UUID.fromString(id)).build();
    }
}
