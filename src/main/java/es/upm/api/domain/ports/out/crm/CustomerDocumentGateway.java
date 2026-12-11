package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.CustomerDocument;

import java.util.List;
import java.util.UUID;

public interface CustomerDocumentGateway {
    void create(CustomerDocument document);

    CustomerDocument read(UUID id);

    List<CustomerDocument> find(UUID customerId, String title, String summary);

    void update(UUID id, String title, String summary);

    void delete(UUID id);
}
