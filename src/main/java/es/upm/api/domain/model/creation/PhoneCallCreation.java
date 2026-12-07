package es.upm.api.domain.model.creation;

import es.upm.api.domain.model.CallDirection;
import es.upm.api.domain.model.CallReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDateTime;
import java.util.UUID;

public record PhoneCallCreation(
        @NotBlank @Pattern(regexp = "(?:\\d{9}|\\+\\d{8,15})") String phoneNumber,
        String contactName, UUID customerId, UUID engagementId, LocalDateTime occurredAt,
        CallDirection direction, @NotNull CallReason reason, @NotBlank String summary, String outcome) {
}
