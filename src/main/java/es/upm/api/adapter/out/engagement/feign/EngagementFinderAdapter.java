package es.upm.api.adapter.out.engagement.feign;

import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
@RequiredArgsConstructor
public class EngagementFinderAdapter implements EngagementFinder {
    private final GoaEngagementClient engagements;

    @Override
    public List<EngagementSnapshot> findOpen(UserSnapshot customer) {
        return engagements.find(customer.getMobile(), true, false).stream()
                .filter(letter -> letter.includes(customer.getId()))
                .map(letter -> new EngagementSnapshot(letter.id(), letter.legalProcedures().stream()
                        .map(GoaEngagementClient.Procedure::title).toList()))
                .toList();
    }
}
