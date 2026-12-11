package es.upm.api.adapter.out.crm.mongo.customerdocument;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

interface CustomerDocumentRepository extends MongoRepository<CustomerDocumentEntity, String> {
    List<CustomerDocumentEntity> findByCustomerIdAndTitleContainingIgnoreCaseOrderByCreatedAtDescIdDesc(String customerId, String title);

    List<CustomerDocumentEntity> findByTitleContainingIgnoreCaseOrderByCreatedAtDescIdDesc(String title);

    List<CustomerDocumentEntity> findByCustomerIdOrderByCreatedAtDescIdDesc(String customerId);
}
