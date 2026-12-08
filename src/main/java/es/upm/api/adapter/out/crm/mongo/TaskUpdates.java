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

    public void reassign(Class<?> entity, String prefix, UUID id, UserSnapshot assignee) {
        Query pending = Query.query(Criteria.where("id").is(id.toString())
                .and(prefix + "assigneeId").ne(null).and(prefix + "resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().set(prefix + "assigneeId", assignee.getId().toString()), entity);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("No se ha encontrado la tarea pendiente.");
        }
    }

    public void complete(Class<?> entity, String prefix, UUID id, UUID employeeId, String notFoundMessage) {
        Criteria owned = Criteria.where("id").is(id.toString()).and(prefix + "assigneeId").is(employeeId.toString());
        Query pending = Query.query(owned).addCriteria(Criteria.where(prefix + "resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().currentDate(prefix + "resolvedAt"), entity);
        if (result.getMatchedCount() == 0 && !mongo.exists(Query.query(owned), entity)) {
            throw new NotFoundException(notFoundMessage);
        }
    }
}
