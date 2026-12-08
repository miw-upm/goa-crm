package es.upm.api.domain.ports.out.engagement;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;

import java.util.List;
import java.util.UUID;

public interface EngagementFinder {
    EngagementSnapshot readById(UUID id);

    List<EngagementSnapshot> findOpen(UserSnapshot customer);
}
