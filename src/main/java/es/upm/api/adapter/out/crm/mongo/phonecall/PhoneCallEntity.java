package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.adapter.out.crm.mongo.worktask.TaskEntity;
import es.upm.api.domain.model.CallDirection;
import es.upm.api.domain.model.CallReason;
import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document
public record PhoneCallEntity(@Id String id, Instant occurredAt, Instant endedAt, String phoneNumber,
                              String contactName, CallDirection direction, CallReason reason, String summary,
                              String outcome, TaskEntity task, String handledById, String customerId,
                              String engagementId) {
    public PhoneCallEntity(PhoneCall call) {
        this(call.getId().toString(), call.getOccurredAt(), call.getEndedAt(), call.getPhoneNumber(),
                call.getCustomer() == null ? call.getContactName() : null,
                call.getDirection(), call.getReason(), call.getSummary(), call.getOutcome(),
                call.getTask() == null ? null : new TaskEntity(call.getTask()),
                call.getHandledBy().getId().toString(),
                call.getCustomer() == null ? null : call.getCustomer().getId().toString(),
                call.getEngagement() == null ? null : call.getEngagement().getId().toString());
    }

    public PhoneCall toDomain() {
        return PhoneCall.builder()
                .id(UUID.fromString(id))
                .occurredAt(occurredAt)
                .endedAt(endedAt)
                .phoneNumber(phoneNumber)
                .contactName(contactName)
                .direction(direction)
                .reason(reason)
                .summary(summary)
                .outcome(outcome)
                .task(task == null ? null : task.toDomain())
                .handledBy(UserSnapshot.builder().id(UUID.fromString(handledById)).build())
                .customer(customerId == null ? null : UserSnapshot.builder().id(UUID.fromString(customerId)).build())
                .engagement(engagementId == null ? null : EngagementSnapshot.builder().id(UUID.fromString(engagementId)).build())
                .build();
    }
}
