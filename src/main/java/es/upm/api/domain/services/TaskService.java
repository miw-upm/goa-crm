package es.upm.api.domain.services;

import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.model.creation.TaskCreation;
import es.upm.api.domain.model.creation.TaskUpdate;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.crm.TaskGateway;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TaskService {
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

    public void update(UUID id, TaskUpdate update, String employeeMobile, boolean ownOnly) {
        TaskCreation fields = update.fields();
        validateFields(fields);
        if (fields.assigneeMobile() == null || fields.assigneeMobile().isBlank()) {
            throw new BadRequestException("Indique el responsable.");
        }
        Task current = workTasks.read(id);
        var currentAssignee = users.readById(current.assignee().getId());
        if (ownOnly && !employeeMobile.equals(currentAssignee.getMobile())) {
            throw new NotFoundException("Tarea no asignada a este empleado.");
        }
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
        if (!currentAssignee.getMobile().equals(fields.assigneeMobile())) {
            assignee = taskFactory.resolveAssignee(fields.assigneeMobile(), users.readEmployee(employeeMobile));
        }
        Task task = new Task(current.id(), fields.type().trim(), fields.description().trim(), fields.priority(),
                assignee, current.createdAt(), fields.reviewDate(), fields.dueDate(), update.resolvedAt(), customer, engagement,
                taskFactory.folder(fields.folder(), customer));
        workTasks.updateTask(task, current.assignee().getId());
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
        return workTasks.findTaskTypes().stream().sorted().toList();
    }

    public Task read(UUID id) {
        return references.resolve(workTasks.read(id));
    }

    public List<Task> find(String mobile, TaskStatus status) {
        return list(users.readEmployee(mobile).getId(), status, null);
    }

    public List<Task> list(UUID employeeId, TaskStatus status, String client) {
        var ids = client == null || client.isBlank() ? null : users.findIds(client.trim());
        var tasks = workTasks.find(status, employeeId, ids);
        references.loadUsers(List.of(), tasks);
        return tasks.stream().map(references::resolve).sorted(Task.ORDER).toList();
    }

    public void reassign(UUID id, String assigneeMobile, String employeeMobile) {
        var assignee = taskFactory.resolveAssignee(assigneeMobile, users.readEmployee(employeeMobile));
        workTasks.reassign(id, assignee);
    }

    public void complete(UUID id, String mobile) {
        UUID employeeId = users.readEmployee(mobile).getId();
        workTasks.complete(id, employeeId);
    }
}
