package es.upm.api.domain.model;

import es.upm.api.domain.model.external.UserSnapshot;

import java.time.Instant;
import java.util.UUID;

public record CustomerDocument(UUID id, UserSnapshot customer, UUID engagementId, String title, String summary,
                               String fileReference, Instant createdAt, UserSnapshot createdBy) {
}
