package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.ports.out.crm.TaskGateway;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.api.domain.ports.out.user.UserFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Comparator;
import java.time.Instant;
import es.upm.api.domain.model.creation.TaskCreation;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.miw.exception.BadRequestException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class TaskService {
    private final PhoneCallGateway calls;
    private final TaskGateway workTasks;
    private final UserFinder users;
    private final TaskFactory taskFactory;

    private final EngagementFinder engagements;

    public Task create(TaskCreation input, String employeeMobile) {
        if (input.type() == null || input.type().isBlank()) {
            throw new BadRequestException("Indique el tipo de tarea.");
        }
        input.validateDates();
        if ((input.customerId() == null) != (input.engagementId() == null)) {
            throw new BadRequestException("Indique el cliente y su hoja de encargo.");
        }
        var customer = input.customerId() == null ? null : users.readCustomer(input.customerId());
        var engagement = customer == null ? null : engagements.findOpen(customer).stream().filter(letter -> letter.getId().equals(input.engagementId()))
                .findFirst().orElseThrow(() -> new BadRequestException("Seleccione una hoja de encargo abierta del cliente."));
        return workTasks.create(taskFactory.create(input, input.type().trim(), users.readEmployee(employeeMobile),
                Instant.now(), customer, engagement));
    }

    public List<String> findTaskTypes() {
        return Stream.concat(workTasks.findTaskTypes().stream(), calls.findTaskTypes().stream())
                .distinct().sorted().toList();
    }

    public Task read(UUID id) {
        return workTasks.read(id);
    }

    public List<TaskRow> find(String mobile, TaskStatus status) {
        return findByAssignee(users.readEmployee(mobile).getId(), status);
    }

    public List<TaskRow> findByAssignee(UUID employeeId, TaskStatus status) {
        return list(employeeId, status, null);
    }

    public List<TaskRow> list(UUID employeeId, TaskStatus status, String client) {
        return Stream.concat(calls.findTasks(employeeId, status, client).stream().map(TaskRow::from),
                        workTasks.find(status, employeeId, client).stream().map(TaskRow::from))
                .sorted(Comparator.comparing(TaskRow::task, Task.ORDER)).toList();
    }

    public void reassign(TaskRow.Type type, UUID id, String assigneeMobile, String employeeMobile) {
        var assignee = taskFactory.resolveAssignee(assigneeMobile, users.readEmployee(employeeMobile));
        switch (type) {
            case PHONE_CALL -> calls.reassign(id, assignee);
            case WORK_TASK -> workTasks.reassign(id, assignee);
        }
    }

    public void complete(TaskRow.Type type, UUID id, String mobile) {
        UUID employeeId = users.readEmployee(mobile).getId();
        switch (type) {
            case PHONE_CALL -> calls.resolve(id, employeeId);
            case WORK_TASK -> workTasks.complete(id, employeeId);
        }
    }
}
