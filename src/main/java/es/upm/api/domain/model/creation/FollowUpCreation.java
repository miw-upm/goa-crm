package es.upm.api.domain.model.creation;

import es.upm.miw.security.Validations;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record FollowUpCreation(@NotBlank String task, @Pattern(regexp = Validations.MOBILE) String assigneeMobile,
                           @NotNull LocalDate followUpDate, LocalDate dueDate) {}
