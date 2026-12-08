package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;

import java.util.List;
import java.util.UUID;

public interface PhoneCallGateway {
    List<PhoneCall> recentForCustomer(UUID customerId);

    PhoneCall read(UUID id);

    PhoneCall create(PhoneCall call);

    List<PhoneCall> findRecent(PhoneCallFindCriteria criteria, List<UUID> customerIds);
}
