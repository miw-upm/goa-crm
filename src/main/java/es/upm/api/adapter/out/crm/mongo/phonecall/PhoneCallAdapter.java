package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.adapter.out.crm.mongo.TaskUpdates;
import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import es.upm.api.adapter.out.crm.mongo.worktask.TaskEntity;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class PhoneCallAdapter implements PhoneCallGateway {
    private final PhoneCallRepository repository;
    private final TaskUpdates updates;
    private final MongoTemplate mongoTemplate;

    @Override
    public List<String> findTaskTypes() {
        return mongoTemplate.findDistinct(new Query(), "task.type", PhoneCallEntity.class, String.class);
    }

    @Override
    public List<PhoneCall> recentForCustomer(UUID customerId) {
        return repository.findTop2ByCustomerIdOrderByOccurredAtDescIdDesc(customerId.toString()).stream()
                .map(PhoneCallEntity::toDomain).toList();
    }

    @Override
    public PhoneCall read(UUID id) {
        return repository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Llamada no encontrada."))
                .toDomain();
    }

    @Override
    public PhoneCall create(PhoneCall call) {
        repository.insert(new PhoneCallEntity(call));
        return call;
    }

    @Override
    public List<PhoneCall> findTasks(UUID employeeId, TaskStatus status, String client, List<UUID> customerIds) {
        Criteria criteria = Criteria.where("task").ne(null);
        if (employeeId != null) criteria.and("task.assigneeId").is(employeeId.toString());
        if (StringUtils.hasText(client)) {
            var words = java.util.Arrays.stream(client.trim().split("\\s+"))
                    .map(word -> Criteria.where("contactName").regex(Pattern.quote(word), "i")).toList();
            criteria.orOperator(knownCustomers(customerIds), new Criteria().andOperator(words));
        }
        switch (status) {
            case PENDING -> criteria.and("task.resolvedAt").is(null);
            case COMPLETED -> criteria.and("task.resolvedAt").ne(null);
            case ALL -> { }
        }
        Query query = Query.query(criteria).with(Sort.by("task.reviewDate", "id"));
        return mongoTemplate.find(query, PhoneCallEntity.class).stream().map(PhoneCallEntity::toDomain).toList();
    }

    @Override
    public void updateTask(UUID id, Task task) {
        Query query = Query.query(Criteria.where("id").is(id.toString()).and("task.id").is(task.id().toString()));
        if (mongoTemplate.updateFirst(query, new Update().set("task", new TaskEntity(task)), PhoneCallEntity.class)
                .getMatchedCount() == 0) {
            throw new NotFoundException("Tarea no encontrada.");
        }
    }

    @Override
    public void reassign(UUID id, UserSnapshot assignee) {
        updates.reassign(PhoneCallEntity.class, "task.", id, assignee);
    }

    @Override
    public void resolve(UUID callId, UUID employeeId) {
        updates.complete(PhoneCallEntity.class, "task.", callId, employeeId, "No se ha encontrado un seguimiento asignado a este empleado.");
    }

    private Criteria knownCustomers(List<UUID> ids) {
        return Criteria.where("customerId").in(ids.stream().map(UUID::toString).toList());
    }

    @Override
    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria, List<UUID> customerIds) {
        Query query = new Query();
        if (criteria.fromDate() != null) {
            query.addCriteria(Criteria.where("occurredAt").gte(criteria.fromDate().atStartOfDay(PhoneCall.OFFICE_ZONE).toInstant()));
        }
        if (StringUtils.hasText(criteria.client())) {
            query.addCriteria(new Criteria().orOperator(knownCustomers(customerIds),
                    Criteria.where("contactName").regex(Pattern.quote(criteria.client().trim()), "i")));
        }
        query.with(Sort.by(Sort.Direction.DESC, "occurredAt", "id")).limit(50);
        return mongoTemplate.find(query, PhoneCallEntity.class).stream().map(PhoneCallEntity::toDomain).toList();
    }
}
