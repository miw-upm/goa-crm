package es.upm.api.adapter.out.engagement.feign;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class EngagementFinderAdapter implements EngagementFinder {
    private final GoaEngagementClient engagements;

    @Override
    public List<EngagementSnapshot> readByIds(List<UUID> ids) {
        return ids.isEmpty() ? List.of() : engagements.readByIds(ids);
    }

    @Override
    public EngagementSnapshot readById(UUID id) {
        return engagements.read(id);
    }

    @Override
    public List<EngagementSnapshot> findOpen(UserSnapshot customer) {
        return engagements.find(customer.getMobile(), true, false).stream()
                .filter(letter -> letter.includes(customer.getId()))
                .map(EngagementSnapshot::ofSummary)
                .toList();
    }
}
