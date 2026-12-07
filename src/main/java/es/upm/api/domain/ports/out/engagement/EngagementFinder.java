package es.upm.api.domain.ports.out.engagement;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import java.util.List;

public interface EngagementFinder {
    List<EngagementSnapshot> findOpen(UserSnapshot customer);
}
