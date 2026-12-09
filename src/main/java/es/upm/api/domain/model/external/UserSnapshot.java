package es.upm.api.domain.model.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private String province;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String role;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Boolean active;

    public String getCity() {
        return role == null || "CUSTOMER".equals(role) ? city : null;
    }

    public String getProvince() {
        return role == null || "CUSTOMER".equals(role) ? province : null;
    }

    public String fullName() {
        return familyName == null ? firstName : firstName + " " + familyName;
    }
}
