package es.upm.api.domain.model.creation;

import es.upm.miw.security.Validations;
import es.upm.miw.exception.BadRequestException;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import es.upm.api.domain.model.Priority;

public record FollowUpCreation(@NotBlank String task, @Pattern(regexp = Validations.MOBILE) String assigneeMobile,
                           @NotNull LocalDate followUpDate, LocalDate dueDate, Priority priority) {
    public void validateDates() {
        if (dueDate != null && dueDate.isBefore(followUpDate)) {
            throw new BadRequestException("La fecha límite debe ser igual o posterior a la fecha de seguimiento.");
        }
    }
}
