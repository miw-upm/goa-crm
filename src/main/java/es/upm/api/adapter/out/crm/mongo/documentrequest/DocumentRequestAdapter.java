package es.upm.api.adapter.out.crm.mongo.documentrequest;

import es.upm.api.domain.model.DocumentRequest;
import es.upm.api.domain.model.FollowUpStatus;
import es.upm.api.domain.ports.out.crm.DocumentRequestGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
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
public class DocumentRequestAdapter implements DocumentRequestGateway {
    private final MongoTemplate mongo;

    public DocumentRequest create(DocumentRequest request) {
        return mongo.insert(DocumentRequestEntity.from(request)).toDomain();
    }

    public DocumentRequest read(UUID id) {
        var entity = mongo.findById(id.toString(), DocumentRequestEntity.class);
        if (entity == null) throw new NotFoundException("Solicitud de documento no encontrada.");
        return entity.toDomain();
    }

    public List<DocumentRequest> find(FollowUpStatus status, UUID assigneeId, String client) {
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
        query.with(Sort.by("followUp.followUpDate", "id"));
        return mongo.find(query, DocumentRequestEntity.class).stream().map(DocumentRequestEntity::toDomain).toList();
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        Query pending = Query.query(Criteria.where("id").is(id.toString())
                .and("followUp.assignee.id").ne(null).and("followUp.resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().set("followUp.assignee", assignee), DocumentRequestEntity.class);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("No se ha encontrado la tarea pendiente.");
        }
    }

    public void receive(UUID id, UUID assigneeId) {
        Criteria owned = Criteria.where("id").is(id.toString()).and("followUp.assignee.id").is(assigneeId);
        Query pending = Query.query(owned).addCriteria(Criteria.where("followUp.resolvedAt").is(null));
        var result = mongo.updateFirst(pending, new Update().currentDate("followUp.resolvedAt"), DocumentRequestEntity.class);
        if (result.getMatchedCount() == 0 && !mongo.exists(Query.query(owned), DocumentRequestEntity.class)) {
            throw new NotFoundException("Solicitud no asignada a este empleado.");
        }
    }
}
