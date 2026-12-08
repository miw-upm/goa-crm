package es.upm.api.adapter.out.crm.mongo.worktask;

import es.upm.api.adapter.out.crm.mongo.FollowUpUpdates;
import es.upm.api.domain.model.WorkTask;
import es.upm.api.domain.model.FollowUpStatus;
import es.upm.api.domain.ports.out.crm.WorkTaskGateway;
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
public class WorkTaskAdapter implements WorkTaskGateway {
    private final FollowUpUpdates followUps;
    private final MongoTemplate mongo;

    public WorkTask create(WorkTask request) {
        return mongo.insert(WorkTaskEntity.from(request)).toDomain();
    }

    public WorkTask read(UUID id) {
        var entity = mongo.findById(id.toString(), WorkTaskEntity.class);
        if (entity == null) throw new NotFoundException("Tarea no encontrada.");
        return entity.toDomain();
    }

    public List<WorkTask> find(FollowUpStatus status, UUID assigneeId, String client) {
        Query query = new Query();
        if (assigneeId != null) query.addCriteria(Criteria.where("followUp.assignee.id").is(assigneeId));
        if (client != null && !client.isBlank()) {
            var words = Arrays.stream(client.trim().split("\\s+"))
                    .map(word -> Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE))
                    .map(pattern -> new Criteria().orOperator(Criteria.where("customer.firstName").regex(pattern),
                            Criteria.where("customer.familyName").regex(pattern)))
                    .toList();
            query.addCriteria(new Criteria().andOperator(words));
        }
        switch (status) {
            case PENDING -> query.addCriteria(Criteria.where("followUp.resolvedAt").is(null));
            case COMPLETED -> query.addCriteria(Criteria.where("followUp.resolvedAt").ne(null));
            case ALL -> { }
        }
        return mongo.find(query, WorkTaskEntity.class).stream().map(WorkTaskEntity::toDomain).toList();
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        followUps.reassign(WorkTaskEntity.class, id, assignee);
    }

    public void complete(UUID id, UUID assigneeId) {
        followUps.complete(WorkTaskEntity.class, id, assigneeId, "Tarea no asignada a este empleado.");
    }
}
