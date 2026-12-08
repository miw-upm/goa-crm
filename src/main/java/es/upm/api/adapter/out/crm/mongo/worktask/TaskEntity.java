package es.upm.api.adapter.out.crm.mongo.worktask;

import es.upm.api.domain.model.Task;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("tasks")
public record TaskEntity(String id, Task task) {
    public TaskEntity(Task task) {
        this(task.id().toString(), task);
    }
}
