package es.upm.api.adapter.in.resources.dtos;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
public class CustomerDocumentUpdateDto {
    @Setter @NotBlank
    private String title;
    @Setter @NotBlank
    private String summary;
    private UUID engagementId;
    @JsonIgnore
    private boolean engagementProvided;

    public void setEngagementId(UUID engagementId) {
        this.engagementId = engagementId;
        this.engagementProvided = true;
    }
}
