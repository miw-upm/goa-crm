package es.upm.api.adapter.out.crm.mongo.phonecall;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.UUID;

interface PhoneCallRepository extends MongoRepository<PhoneCallEntity, String> {
    List<PhoneCallEntity> findTop2ByCustomer_IdOrderByOccurredAtDescIdDesc(UUID customerId);
}
