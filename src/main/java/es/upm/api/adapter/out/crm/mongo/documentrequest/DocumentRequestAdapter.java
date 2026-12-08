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

    public List<DocumentRequest> find(FollowUpStatus status, UUID assigneeId) {
        Query query = new Query();
        if (assigneeId != null) query.addCriteria(Criteria.where("followUp.assignee.id").is(assigneeId));
        switch (status) {
            case PENDING -> query.addCriteria(Criteria.where("followUp.resolvedAt").is(null));
            case COMPLETED -> query.addCriteria(Criteria.where("followUp.resolvedAt").ne(null));
            case ALL -> { }
        }
        query.with(Sort.by("followUp.followUpDate", "id"));
        return mongo.find(query, DocumentRequestEntity.class).stream().map(DocumentRequestEntity::toDomain).toList();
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
