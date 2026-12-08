package es.upm.api.domain.model;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PhoneCall {
    public static final ZoneId OFFICE_ZONE = ZoneId.of("Europe/Madrid");

    private UUID id;

    @NotNull
    private Instant occurredAt;

    private Instant endedAt;

    @NotBlank
    private String phoneNumber;

    private String contactName;

    @NotNull
    private CallDirection direction;

    private CallReason reason;

    @NotBlank
    private String summary;

    private String outcome;
    private WorkTask task;

    private UserSnapshot handledBy;

    private UserSnapshot customer;
    private EngagementSnapshot engagement;

    public void attachTask(FollowUp followUp) {
        this.task = new WorkTask(id, "Llamada telefónica", null, null, endedAt, customer, engagement, followUp);
    }

    public Long getDurationMinutes() {
        if (occurredAt == null || endedAt == null) {
            return null;
        }
        return occurredAt.isAfter(endedAt) ? null : Duration.between(occurredAt, endedAt).toMinutes();
    }
}
