package es.upm.api.domain.model.creation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record TaskUpdate(@NotNull @Valid TaskCreation fields, Instant resolvedAt) {
}
