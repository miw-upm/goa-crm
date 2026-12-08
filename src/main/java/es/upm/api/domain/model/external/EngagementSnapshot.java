package es.upm.api.domain.model.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;
import java.util.UUID;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EngagementSnapshot {
    private UUID id;
    @Builder.Default
    private List<String> procedureTitles = List.of();
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private UserSnapshot owner;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private List<UserSnapshot> attachments;

    public record Procedure(String title) {}

    @JsonProperty(value = "legalProcedures", access = JsonProperty.Access.WRITE_ONLY)
    private void setLegalProcedures(List<Procedure> procedures) {
        procedureTitles = procedures == null ? List.of() : procedures.stream().map(Procedure::title).toList();
    }

    public boolean includes(UUID customerId) {
        return (owner != null && customerId.equals(owner.getId()))
                || (attachments != null && attachments.stream().anyMatch(client -> customerId.equals(client.getId())));
    }
}
