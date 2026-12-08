package es.upm.api.adapter.out.crm.mongo.phonecall;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

interface PhoneCallRepository extends MongoRepository<PhoneCallEntity, String> {
    List<PhoneCallEntity> findTop2ByCustomerIdOrderByOccurredAtDescIdDesc(String customerId);
}
