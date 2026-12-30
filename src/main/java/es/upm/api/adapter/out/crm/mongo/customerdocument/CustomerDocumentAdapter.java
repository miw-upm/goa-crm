package es.upm.api.adapter.out.crm.mongo.customerdocument;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;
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
    public List<String> findFolders(UUID customerId) {
        Query query = Query.query(Criteria.where("customerId").is(customerId.toString()).and("folder").ne(null));
        return mongoTemplate.findDistinct(query, "folder", CustomerDocumentEntity.class, String.class);
    }

    @Override
    public List<CustomerDocument> find(CustomerDocumentFindCriteria criteria) {
        Query query = new Query();
        if (criteria.getCustomerId() != null) {
            query.addCriteria(Criteria.where("customerId").is(criteria.getCustomerId().toString()));
        }
        if (criteria.getEngagementId() != null) {
            query.addCriteria(Criteria.where("engagementId").is(criteria.getEngagementId().toString()));
        }
        if (StringUtils.hasText(criteria.getFolder())) {
            Criteria folder = Criteria.where("folder");
            query.addCriteria(Boolean.TRUE.equals(criteria.getExactFolder()) ? folder.is(criteria.getFolder())
                    : folder.regex(Pattern.quote(criteria.getFolder()), "i"));
        }
        if (StringUtils.hasText(criteria.getTitle())) {
            query.addCriteria(Criteria.where("title").regex(Pattern.quote(criteria.getTitle().strip()), "i"));
        }
        if (StringUtils.hasText(criteria.getSummary())) {
            query.addCriteria(Criteria.where("summary").regex(Pattern.quote(criteria.getSummary().strip()), "i"));
        }
        query.with(Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return mongoTemplate.find(query, CustomerDocumentEntity.class).stream().map(CustomerDocumentEntity::toDomain).toList();
    }

    @Override
    public void update(UUID id, String title, String summary, boolean engagementProvided, UUID engagementId) {
        var update = Update.update("title", title).set("summary", summary);
        if (engagementProvided) {
            update.set("engagementId", engagementId == null ? null : engagementId.toString());
        }
        var result = mongoTemplate.updateFirst(Query.query(Criteria.where("id").is(id.toString())),
                update, CustomerDocumentEntity.class);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("Documento no encontrado.");
        }
    }

    @Override
    public void delete(UUID id) {
        repository.deleteById(id.toString());
    }
}
