package es.upm.api.domain.model.external;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    @JsonIncludeProperties({"id", "firstName", "familyName"})
    private UserSnapshot owner;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private List<UserSnapshot> attachments;

    @JsonProperty(value = "legalProcedures", access = JsonProperty.Access.WRITE_ONLY)
    private void setLegalProcedures(List<Procedure> procedures) {
        procedureTitles = procedures == null ? List.of() : procedures.stream().map(Procedure::title).toList();
    }

    public EngagementSnapshot ofSummary() {
        return EngagementSnapshot.builder().id(id).procedureTitles(procedureTitles).build();
    }

    public boolean includes(UUID customerId) {
        return (owner != null && customerId.equals(owner.getId()))
                || (attachments != null && attachments.stream().anyMatch(client -> customerId.equals(client.getId())));
    }

    public record Procedure(String title) {
    }
}
