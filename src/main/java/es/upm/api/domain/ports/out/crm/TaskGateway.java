package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.model.external.UserSnapshot;

import java.util.List;
import java.util.UUID;

public interface TaskGateway {
    List<String> findTaskTypes();

    Task create(Task request);

    Task read(UUID id);

    List<Task> find(TaskStatus status, UUID assigneeId, List<UUID> customerIds);

    void updateTask(Task task, UUID previousAssigneeId);

    void reassign(UUID id, UserSnapshot assignee);

    void complete(UUID id, UUID assigneeId);
}
