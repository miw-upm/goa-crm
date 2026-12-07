package es.upm.api.domain.model.external;

import lombok.*;
import java.util.List;
import java.util.UUID;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EngagementSnapshot {
    private UUID id;
    private List<String> procedureTitles;
}
