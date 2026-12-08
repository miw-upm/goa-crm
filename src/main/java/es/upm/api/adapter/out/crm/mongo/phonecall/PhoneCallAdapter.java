package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import es.upm.api.adapter.out.crm.mongo.worktask.TaskEntity;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class PhoneCallAdapter implements PhoneCallGateway {
    private final PhoneCallRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public List<PhoneCall> recentForCustomer(UUID customerId) {
        return toDomain(repository.findTop2ByCustomerIdOrderByOccurredAtDescIdDesc(customerId.toString()));
    }

    @Override
    public PhoneCall read(UUID id) {
        var entity = repository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Llamada no encontrada."));
        return toDomain(List.of(entity)).getFirst();
    }

    @Override
    public PhoneCall create(PhoneCall call) {
        if (call.getTask() != null) {
            mongoTemplate.insert(new TaskEntity(call.getTask()));
        }
        repository.insert(new PhoneCallEntity(call));
        return call;
    }

    private List<PhoneCall> toDomain(List<PhoneCallEntity> calls) {
        var ids = calls.stream().map(PhoneCallEntity::taskId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return calls.stream().map(call -> call.toDomain(null)).toList();
        }
        var tasks = mongoTemplate.find(Query.query(Criteria.where("id").in(ids)), TaskEntity.class).stream()
                .collect(Collectors.toMap(TaskEntity::id, TaskEntity::toDomain));
        return calls.stream().map(call -> call.toDomain(tasks.get(call.taskId()))).toList();
    }

    private Criteria knownCustomers(List<UUID> ids) {
        return Criteria.where("customerId").in(ids.stream().map(UUID::toString).toList());
    }

    @Override
    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria, List<UUID> customerIds) {
        Query query = new Query();
        if (criteria.taskId() != null) query.addCriteria(Criteria.where("taskId").is(criteria.taskId().toString()));
        if (criteria.fromDate() != null) {
            query.addCriteria(Criteria.where("occurredAt").gte(criteria.fromDate().atStartOfDay(PhoneCall.OFFICE_ZONE).toInstant()));
        }
        if (StringUtils.hasText(criteria.client())) {
            query.addCriteria(new Criteria().orOperator(knownCustomers(customerIds),
                    Criteria.where("contactName").regex(Pattern.quote(criteria.client().trim()), "i")));
        }
        query.with(Sort.by(Sort.Direction.DESC, "occurredAt", "id")).limit(50);
        return toDomain(mongoTemplate.find(query, PhoneCallEntity.class));
    }
}
