package es.upm.api.adapter.out.crm.mongo.customerdocument;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.ports.out.crm.CustomerDocumentGateway;
import es.upm.miw.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CustomerDocumentAdapter implements CustomerDocumentGateway {
    private final CustomerDocumentRepository repository;

    @Override
    public void create(CustomerDocument document) {
        repository.insert(new CustomerDocumentEntity(document));
    }

    @Override
    public CustomerDocument read(UUID id) {
        return repository.findById(id.toString()).orElseThrow(() -> new NotFoundException("Documento no encontrado.")).toDomain();
    }

    @Override
    public List<CustomerDocument> find(UUID customerId, String title) {
        List<CustomerDocumentEntity> found;
        if (customerId == null) {
            found = repository.findByTitleContainingIgnoreCaseOrderByCreatedAtDescIdDesc(title.strip());
        } else if (title == null || title.isBlank()) {
            found = repository.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId.toString());
        } else {
            found = repository.findByCustomerIdAndTitleContainingIgnoreCaseOrderByCreatedAtDescIdDesc(customerId.toString(), title.strip());
        }
        return found.stream().map(CustomerDocumentEntity::toDomain).toList();
    }

    @Override
    public void delete(UUID id) {
        repository.deleteById(id.toString());
    }
}
