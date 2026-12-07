package es.upm.api.domain.model.external;

import lombok.*;
import java.util.UUID;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSnapshot {
    private UUID id;
    private String firstName;
    private String familyName;
    private String mobile;
    private String city;

    public String fullName() {
        return familyName == null ? firstName : firstName + " " + familyName;
    }
}
