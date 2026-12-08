package es.upm.api.domain.model;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import java.time.Instant;
import java.util.UUID;

public record WorkTask(UUID id, String type, String documentName, String requestedFrom, Instant createdAt,
                              UserSnapshot customer, EngagementSnapshot engagement, FollowUp followUp) {

}
