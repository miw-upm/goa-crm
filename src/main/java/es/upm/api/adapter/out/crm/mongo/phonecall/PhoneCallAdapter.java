package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.adapter.out.crm.mongo.FollowUpUpdates;
import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.FollowUpStatus;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class PhoneCallAdapter implements PhoneCallGateway {
    private final PhoneCallRepository repository;
    private final FollowUpUpdates followUps;
    private final MongoTemplate mongoTemplate;

    @Override
    public List<PhoneCall> recentForCustomer(UUID customerId) {
        return repository.findTop2ByCustomer_IdOrderByOccurredAtDescIdDesc(customerId).stream()
                .map(PhoneCallEntity::toDomain).toList();
    }

    @Override
    public PhoneCall read(UUID id) {
        return repository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Llamada no encontrada."))
                .toDomain();
    }

    @Override
    public PhoneCall create(PhoneCall call) {
        return repository.insert(new PhoneCallEntity(call)).toDomain();
    }

    @Override
    public List<PhoneCall> findFollowUps(UUID employeeId, FollowUpStatus status, String client) {
        Criteria criteria = Criteria.where("followUp").ne(null);
        if (employeeId != null) criteria.and("followUp.assignee.id").is(employeeId);
        if (StringUtils.hasText(client)) {
            var words = java.util.Arrays.stream(client.trim().split("\\s+"))
                    .map(word -> Criteria.where("contactName").regex(Pattern.quote(word), "i")).toList();
            criteria.andOperator(words);
        }
        switch (status) {
            case PENDING -> criteria.and("followUp.resolvedAt").is(null);
            case COMPLETED -> criteria.and("followUp.resolvedAt").ne(null);
            case ALL -> { }
        }
        Query query = Query.query(criteria).with(Sort.by("followUp.followUpDate", "id"));
        return mongoTemplate.find(query, PhoneCallEntity.class).stream().map(PhoneCallEntity::toDomain).toList();
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        followUps.reassign(PhoneCallEntity.class, id, assignee);
    }

    @Override
    public void resolve(UUID callId, UUID employeeId) {
        followUps.complete(PhoneCallEntity.class, callId, employeeId, "No se ha encontrado un seguimiento asignado a este empleado.");
    }

    @Override
    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria) {
        Query query = new Query();
        if (criteria.fromDate() != null) {
            query.addCriteria(Criteria.where("occurredAt").gte(criteria.fromDate().atStartOfDay(PhoneCall.OFFICE_ZONE).toInstant()));
        }
        if (StringUtils.hasText(criteria.client())) {
            query.addCriteria(Criteria.where("contactName").regex(Pattern.quote(criteria.client().trim()), "i"));
        }
        query.with(Sort.by(Sort.Direction.DESC, "occurredAt", "id")).limit(50);
        return mongoTemplate.find(query, PhoneCallEntity.class).stream().map(PhoneCallEntity::toDomain).toList();
    }
}
