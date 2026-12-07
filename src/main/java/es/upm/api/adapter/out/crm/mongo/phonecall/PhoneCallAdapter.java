package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class PhoneCallAdapter implements PhoneCallGateway {
    private final PhoneCallRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public PhoneCall create(PhoneCall call) {
        return repository.insert(new PhoneCallEntity(call)).toDomain();
    }

    @Override
    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria) {
        Query query = new Query();
        if (criteria.fromDate() != null) {
            query.addCriteria(Criteria.where("occurredAt").gte(criteria.fromDate().atStartOfDay()));
        }
        if (StringUtils.hasText(criteria.client())) {
            query.addCriteria(Criteria.where("contactName").regex(Pattern.quote(criteria.client().trim()), "i"));
        }
        query.with(Sort.by(Sort.Direction.DESC, "occurredAt", "id")).limit(50);
        return mongoTemplate.find(query, PhoneCallEntity.class).stream().map(PhoneCallEntity::toDomain).toList();
    }
}
