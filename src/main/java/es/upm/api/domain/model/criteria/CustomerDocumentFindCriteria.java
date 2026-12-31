package es.upm.api.domain.model.criteria;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDocumentFindCriteria {
    private UUID customerId;
    private UUID engagementId;
    private String title;
    private String summary;
    private String folder;
    private Boolean exactFolder;

    public boolean isEmpty() {
        return customerId == null && engagementId == null
                && (title == null || title.isBlank()) && (summary == null || summary.isBlank())
                && (folder == null || folder.isBlank());
    }
}
