package es.upm.api.domain.model.creation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DocumentRequestCreation(@NotNull UUID customerId, @NotNull UUID engagementId,
                                      @NotBlank String documentName, @NotBlank String requestedFrom,
                                      @NotNull @Valid FollowUpCreation followUp) {}
