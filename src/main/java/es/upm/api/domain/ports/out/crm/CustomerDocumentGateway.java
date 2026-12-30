package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;

import java.util.List;
import java.util.UUID;

public interface CustomerDocumentGateway {
    void create(CustomerDocument document);

    CustomerDocument read(UUID id);

    List<CustomerDocument> find(CustomerDocumentFindCriteria criteria);

    List<String> findFolders(UUID customerId);

    void update(UUID id, String title, String summary, boolean engagementProvided, UUID engagementId);

    void delete(UUID id);
}
