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
import java.util.Arrays;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class TaskAdapter implements TaskGateway {
    private final TaskUpdates updates;
    private final MongoTemplate mongo;

    @Override
    public List<String> findTaskTypes() {
        return mongo.findDistinct(new Query(), "task.type", TaskEntity.class, String.class);
    }

    public Task create(Task request) {
        return mongo.insert(new TaskEntity(request)).task();
    }

    public Task read(UUID id) {
        var entity = mongo.findById(id.toString(), TaskEntity.class);
        if (entity == null) throw new NotFoundException("Tarea no encontrada.");
        return entity.task();
    }

    public List<Task> find(TaskStatus status, UUID assigneeId, String client) {
        Query query = new Query();
        if (assigneeId != null) query.addCriteria(Criteria.where("task.assignee.id").is(assigneeId));
        if (client != null && !client.isBlank()) {
            var words = Arrays.stream(client.trim().split("\\s+"))
                    .map(word -> Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE))
                    .map(pattern -> new Criteria().orOperator(Criteria.where("task.customer.firstName").regex(pattern),
                            Criteria.where("task.customer.familyName").regex(pattern)))
                    .toList();
            query.addCriteria(new Criteria().andOperator(words));
        }
        switch (status) {
            case PENDING -> query.addCriteria(Criteria.where("task.resolvedAt").is(null));
            case COMPLETED -> query.addCriteria(Criteria.where("task.resolvedAt").ne(null));
            case ALL -> { }
        }
        return mongo.find(query, TaskEntity.class).stream().map(TaskEntity::task).toList();
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        updates.reassign(TaskEntity.class, id, assignee);
    }

    public void complete(UUID id, UUID assigneeId) {
        updates.complete(TaskEntity.class, id, assigneeId, "Tarea no asignada a este empleado.");
    }
}
