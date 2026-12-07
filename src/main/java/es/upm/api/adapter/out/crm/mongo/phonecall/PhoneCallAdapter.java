package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class PhoneCallAdapter implements PhoneCallGateway {
    private final PhoneCallRepository repository;

    @Override
    public PhoneCall create(PhoneCall call) {
        return repository.insert(new PhoneCallEntity(call)).toDomain();
    }

    @Override
    public List<PhoneCall> findRecent() {
        return repository.findTop50ByOrderByOccurredAtDescIdDesc().stream().map(PhoneCallEntity::toDomain).toList();
    }
}
