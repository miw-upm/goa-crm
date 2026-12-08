package es.upm.api.adapter.out.crm.mongo.worktask;

import es.upm.api.adapter.out.crm.mongo.TaskUpdates;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.ports.out.crm.TaskGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;

@Repository
@RequiredArgsConstructor
public class TaskAdapter implements TaskGateway {
    private final TaskUpdates updates;
    private final MongoTemplate mongo;

    @Override
    public List<String> findTaskTypes() {
        return mongo.findDistinct(new Query(), "type", TaskEntity.class, String.class);
    }

    public Task create(Task request) {
        mongo.insert(new TaskEntity(request));
        return request;
    }

    public Task read(UUID id) {
        var entity = mongo.findById(id.toString(), TaskEntity.class);
        if (entity == null) throw new NotFoundException("Tarea no encontrada.");
        return entity.toDomain();
    }

    public List<Task> find(TaskStatus status, UUID assigneeId, List<UUID> customerIds) {
        Query query = new Query();
        if (assigneeId != null) query.addCriteria(Criteria.where("assigneeId").is(assigneeId.toString()));
        if (customerIds != null) {
            query.addCriteria(Criteria.where("customerId").in(customerIds.stream().map(UUID::toString).toList()));
        }
        switch (status) {
            case PENDING -> query.addCriteria(Criteria.where("resolvedAt").is(null));
            case COMPLETED -> query.addCriteria(Criteria.where("resolvedAt").ne(null));
            case ALL -> { }
        }
        return mongo.find(query, TaskEntity.class).stream().map(TaskEntity::toDomain).toList();
    }

    @Override
    public void updateTask(UUID id, Task task) {
        if (!id.equals(task.id()) || mongo.findAndReplace(Query.query(Criteria.where("id").is(id.toString())),
                new TaskEntity(task)) == null) {
            throw new NotFoundException("Tarea no encontrada.");
        }
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        updates.reassign(TaskEntity.class, "", id, assignee);
    }

    public void complete(UUID id, UUID assigneeId) {
        updates.complete(TaskEntity.class, "", id, assigneeId, "Tarea no asignada a este empleado.");
    }
}
