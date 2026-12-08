package es.upm.api.domain.model.creation;

import es.upm.miw.security.Validations;
import es.upm.miw.exception.BadRequestException;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import es.upm.api.domain.model.Priority;

public record TaskCreation(java.util.UUID customerId, java.util.UUID engagementId, String type,
                           @NotBlank String description, @Pattern(regexp = Validations.MOBILE) String assigneeMobile,
                           @NotNull LocalDate reviewDate, LocalDate dueDate, Priority priority) {
    public void validateDates() {
        if (dueDate != null && dueDate.isBefore(reviewDate)) {
            throw new BadRequestException("La fecha límite debe ser igual o posterior a la fecha de seguimiento.");
        }
    }
}
