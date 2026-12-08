package es.upm.api.domain.model.creation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record WorkTaskCreation(UUID customerId, UUID engagementId,
                                      @NotBlank String type,
                                      @NotNull @Valid FollowUpCreation followUp) {}
