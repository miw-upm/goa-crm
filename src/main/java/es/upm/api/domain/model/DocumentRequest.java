package es.upm.api.domain.model;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import java.time.Instant;
import java.util.UUID;

public record DocumentRequest(UUID id, String documentName, String requestedFrom, Instant requestedAt,
                              UserSnapshot customer, EngagementSnapshot engagement, FollowUp followUp) {
    public Instant getReceivedAt() {
        return followUp.resolvedAt();
    }
}
