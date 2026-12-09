package es.upm.api.domain.model.creation;

import es.upm.api.domain.model.CallDirection;
import es.upm.api.domain.model.CallReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;
import java.util.UUID;

public record PhoneCallCreation(
        @NotBlank @Pattern(regexp = "(?:\\d{9}|\\+\\d{8,15})") String phoneNumber,
        String contactName, UUID engagementId, @NotNull Instant occurredAt, Instant endedAt,
        @NotNull CallDirection direction, @NotNull CallReason reason, @NotBlank String summary, String outcome,
        @Valid TaskCreation task) {
}
