package es.upm.api.domain.services;

import es.upm.api.domain.model.FollowUp;
import es.upm.api.domain.model.creation.FollowUpCreation;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.user.UserFinder;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FollowUpFactory {
    private final UserFinder users;

    public FollowUp create(FollowUpCreation followUp, UserSnapshot employee) {
        UserSnapshot assignee = resolveAssignee(followUp.assigneeMobile(), employee);
        return new FollowUp(followUp.task().trim(), assignee, followUp.followUpDate(), followUp.dueDate(), null, followUp.priority());
    }

    public UserSnapshot resolveAssignee(String mobile, UserSnapshot employee) {
        if (mobile == null || employee.getMobile().equals(mobile)) {
            return employee;
        }
        return users.readEmployee(mobile, List.of("MANAGER", "LAWYER", "OPERATOR"));
    }
}
