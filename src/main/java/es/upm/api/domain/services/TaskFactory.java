package es.upm.api.domain.services;

import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.creation.TaskCreation;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskFactory {
    private final UserFinder users;

    public Task create(TaskCreation input, String type, UserSnapshot employee, Instant createdAt,
                       UserSnapshot customer, EngagementSnapshot engagement) {
        return new Task(UUID.randomUUID(), type, input.description().trim(), input.priority(),
                resolveAssignee(input.assigneeMobile(), employee), createdAt, input.reviewDate(),
                input.dueDate(), null, customer, engagement, folder(input.folder(), customer));
    }

    String folder(String folder, UserSnapshot customer) {
        String name = CustomerDocumentFolder.normalize(folder);
        if (name != null && customer == null) {
            throw new BadRequestException("La carpeta requiere un cliente.");
        }
        return name;
    }

    public UserSnapshot resolveAssignee(String mobile, UserSnapshot employee) {
        if (mobile == null || employee.getMobile().equals(mobile)) {
            return employee;
        }
        return users.readEmployee(mobile);
    }
}
