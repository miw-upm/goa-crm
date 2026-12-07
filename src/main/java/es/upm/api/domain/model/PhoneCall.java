package es.upm.api.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PhoneCall {
    public static final ZoneId OFFICE_ZONE = ZoneId.of("Europe/Madrid");

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private UUID id;

    @Builder.Default
    @NotNull
    private LocalDateTime occurredAt = LocalDateTime.now(OFFICE_ZONE);

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant endedAt;

    @NotBlank
    private String phoneNumber;

    private String contactName;

    @Builder.Default
    @NotNull
    private CallDirection direction = CallDirection.INCOMING;

    private CallReason reason;

    @NotBlank
    private String summary;

    private String outcome;
    private CallFollowUp followUp;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private UserSnapshot handledBy;

    private UserSnapshot customer;
    private EngagementSnapshot engagement;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public Long getDurationMinutes() {
        if (occurredAt == null || endedAt == null) {
            return null;
        }
        Instant start = occurredAt.atZone(OFFICE_ZONE).toInstant();
        return start.isAfter(endedAt) ? null : Duration.between(start, endedAt).toMinutes();
    }
}
