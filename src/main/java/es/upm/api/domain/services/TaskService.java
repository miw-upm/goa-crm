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
import java.util.Objects;
import es.upm.api.domain.model.creation.TaskUpdate;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.miw.exception.NotFoundException;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class TaskService {
    private final PhoneCallGateway calls;
    private final TaskGateway workTasks;
    private final CrmReferences references;
    private final UserFinder users;
    private final TaskFactory taskFactory;

    private final EngagementFinder engagements;

    public Task create(TaskCreation input, String employeeMobile) {
        validateFields(input);
        if ((input.customerId() == null) != (input.engagementId() == null)) {
            throw new BadRequestException("Indique el cliente y su hoja de encargo.");
        }
        var customer = input.customerId() == null ? null : users.readCustomer(input.customerId());
        var engagement = findEngagement(customer, input.engagementId());
        return workTasks.create(taskFactory.create(input, input.type().trim(), users.readEmployee(employeeMobile),
                Instant.now(), customer, engagement));
    }

    public void update(TaskRow.Type origin, UUID id, TaskUpdate update, String employeeMobile) {
        TaskCreation fields = update.fields();
        validateFields(fields);
        if (fields.assigneeMobile() == null || fields.assigneeMobile().isBlank()) {
            throw new BadRequestException("Indique el responsable.");
        }
        Task current = switch (origin) {
            case PHONE_CALL -> calls.read(id).getTask();
            case WORK_TASK -> workTasks.read(id);
        };
        if (current == null) throw new NotFoundException("Tarea no encontrada.");
        if (update.resolvedAt() != null && update.resolvedAt().isBefore(current.createdAt())) {
            throw new BadRequestException("El cierre debe ser igual o posterior a la creación.");
        }

        var customer = current.customer();
        var engagement = current.engagement();
        if (!Objects.equals(fields.customerId(), customer == null ? null : customer.getId())
                || !Objects.equals(fields.engagementId(), engagement == null ? null : engagement.getId())) {
            if ((fields.customerId() == null) != (fields.engagementId() == null)) {
                throw new BadRequestException("Indique el cliente y su hoja de encargo.");
            }
            customer = fields.customerId() == null ? null : users.readCustomer(fields.customerId());
            engagement = findEngagement(customer, fields.engagementId());
        }
        var assignee = current.assignee();
        if (!users.readById(assignee.getId()).getMobile().equals(fields.assigneeMobile())) {
            assignee = taskFactory.resolveAssignee(fields.assigneeMobile(), users.readEmployee(employeeMobile));
        }
        Task task = new Task(current.id(), fields.type().trim(), fields.description().trim(), fields.priority(),
                assignee, current.createdAt(), fields.reviewDate(), fields.dueDate(), update.resolvedAt(), customer, engagement);
        switch (origin) {
            case PHONE_CALL -> calls.updateTask(id, task);
            case WORK_TASK -> workTasks.updateTask(id, task);
        }
    }

    private void validateFields(TaskCreation input) {
        if (input.type() == null || input.type().isBlank()) throw new BadRequestException("Indique el tipo de tarea.");
        input.validateDates();
    }

    private EngagementSnapshot findEngagement(UserSnapshot customer, UUID id) {
        if (customer == null) return null;
        return engagements.findOpen(customer).stream().filter(letter -> letter.getId().equals(id))
                .findFirst().orElseThrow(() -> new BadRequestException("Seleccione una hoja de encargo abierta del cliente."));
    }

    public List<String> findTaskTypes() {
        return Stream.concat(workTasks.findTaskTypes().stream(), calls.findTaskTypes().stream())
                .distinct().sorted().toList();
    }

    public Task read(UUID id) {
        return references.resolve(workTasks.read(id));
    }

    public List<TaskRow> find(String mobile, TaskStatus status) {
        return findByAssignee(users.readEmployee(mobile).getId(), status);
    }

    public List<TaskRow> findByAssignee(UUID employeeId, TaskStatus status) {
        return list(employeeId, status, null);
    }

    public List<TaskRow> list(UUID employeeId, TaskStatus status, String client) {
        var ids = client == null || client.isBlank() ? null : users.findIds(client.trim());
        var phoneCalls = calls.findTasks(employeeId, status, client, ids);
        var tasks = workTasks.find(status, employeeId, ids);
        references.loadUsers(phoneCalls, tasks);
        return Stream.concat(phoneCalls.stream().map(references::resolve).map(TaskRow::from),
                        tasks.stream().map(references::resolve).map(TaskRow::from))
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
