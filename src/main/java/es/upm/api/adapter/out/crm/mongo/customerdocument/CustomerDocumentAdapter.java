package es.upm.api.adapter.out.crm.mongo.customerdocument;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.ports.out.crm.CustomerDocumentGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class CustomerDocumentAdapter implements CustomerDocumentGateway {
    private final CustomerDocumentRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public void create(CustomerDocument document) {
        repository.insert(new CustomerDocumentEntity(document));
    }

    @Override
    public CustomerDocument read(UUID id) {
        return repository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Documento no encontrado.")).toDomain();
    }

    @Override
    public List<CustomerDocument> find(UUID customerId, String title, String summary) {
        Query query = new Query();
        if (customerId != null) {
            query.addCriteria(Criteria.where("customerId").is(customerId.toString()));
        }
        if (StringUtils.hasText(title)) {
            query.addCriteria(Criteria.where("title").regex(Pattern.quote(title.strip()), "i"));
        }
        if (StringUtils.hasText(summary)) {
            query.addCriteria(Criteria.where("summary").regex(Pattern.quote(summary.strip()), "i"));
        }
        query.with(Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return mongoTemplate.find(query, CustomerDocumentEntity.class).stream().map(CustomerDocumentEntity::toDomain).toList();
    }

    @Override
    public void update(UUID id, String title, String summary) {
        var result = mongoTemplate.updateFirst(Query.query(Criteria.where("id").is(id.toString())),
                Update.update("title", title).set("summary", summary), CustomerDocumentEntity.class);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("Documento no encontrado.");
        }
    }

    @Override
    public void delete(UUID id) {
        repository.deleteById(id.toString());
    }
}
