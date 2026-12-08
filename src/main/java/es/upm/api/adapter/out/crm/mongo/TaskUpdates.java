package es.upm.api.adapter.out.crm.mongo;

import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskUpdates {
    private final MongoTemplate mongo;

    public void reassign(Class<?> entity, UUID id, UserSnapshot assignee) {
        Query pending = Query.query(Criteria.where("id").is(id.toString())
                .and("task.assignee.id").ne(null).and("task.resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().set("task.assignee", assignee), entity);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("No se ha encontrado la tarea pendiente.");
        }
    }

    public void complete(Class<?> entity, UUID id, UUID employeeId, String notFoundMessage) {
        Criteria owned = Criteria.where("id").is(id.toString()).and("task.assignee.id").is(employeeId);
        Query pending = Query.query(owned).addCriteria(Criteria.where("task.resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().currentDate("task.resolvedAt"), entity);
        if (result.getMatchedCount() == 0 && !mongo.exists(Query.query(owned), entity)) {
            throw new NotFoundException(notFoundMessage);
        }
    }
}
