package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import java.util.List;

public interface PhoneCallGateway {
    PhoneCall create(PhoneCall call);
    List<PhoneCall> findRecent(PhoneCallFindCriteria criteria);
}
