package es.upm.api.adapter.out.crm.mongo.customerdocument;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document
public record CustomerDocumentEntity(@Id String id, String customerId, String engagementId, String title, String summary,
                                     String fileReference, Instant createdAt, String createdById) {
    public CustomerDocumentEntity(CustomerDocument document) {
        this(document.id().toString(), document.customer().getId().toString(),
                document.engagementId() == null ? null : document.engagementId().toString(), document.title(),
                document.summary(), document.fileReference(), document.createdAt(), document.createdBy().getId().toString());
    }

    public CustomerDocument toDomain() {
        return new CustomerDocument(UUID.fromString(id), user(customerId), engagementId == null ? null : UUID.fromString(engagementId), title, summary, fileReference,
                createdAt, user(createdById));
    }

    private static UserSnapshot user(String id) {
        return UserSnapshot.builder().id(UUID.fromString(id)).build();
    }
}
