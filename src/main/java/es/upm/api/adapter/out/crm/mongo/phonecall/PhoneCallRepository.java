package es.upm.api.adapter.out.crm.mongo.phonecall;

import org.springframework.data.mongodb.repository.MongoRepository;

interface PhoneCallRepository extends MongoRepository<PhoneCallEntity, String> {
}
