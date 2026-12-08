package es.upm.api.domain.services;

import es.upm.api.domain.model.FollowUp;
import es.upm.api.domain.model.creation.FollowUpCreation;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FollowUpFactory {
    private final UserFinder users;

    public FollowUp create(FollowUpCreation followUp, UserSnapshot employee) {
        if (followUp.dueDate() != null && followUp.dueDate().isBefore(followUp.followUpDate())) {
            throw new BadRequestException("La fecha límite debe ser igual o posterior a la fecha de seguimiento.");
        }
        UserSnapshot assignee = followUp.assigneeMobile() == null || employee.getMobile().equals(followUp.assigneeMobile())
                ? employee : users.readAssignableEmployee(followUp.assigneeMobile());
        return new FollowUp(followUp.task().trim(), assignee, followUp.followUpDate(), followUp.dueDate(), null);
    }
}
