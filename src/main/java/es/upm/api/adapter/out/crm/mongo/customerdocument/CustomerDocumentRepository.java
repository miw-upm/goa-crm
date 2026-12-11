package es.upm.api.adapter.out.crm.mongo.customerdocument;

import org.springframework.data.mongodb.repository.MongoRepository;

interface CustomerDocumentRepository extends MongoRepository<CustomerDocumentEntity, String> {
}
