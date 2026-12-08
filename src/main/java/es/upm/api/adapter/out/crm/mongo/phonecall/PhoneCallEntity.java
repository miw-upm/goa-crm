package es.upm.api.adapter.out.crm.mongo.phonecall;

import es.upm.api.domain.model.*;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@Document
public class PhoneCallEntity {
    @Id
    private String id;
    private Instant occurredAt;
    private Instant endedAt;
    private String phoneNumber;
    private String contactName;
    private CallDirection direction;
    private CallReason reason;
    private String summary;
    private String outcome;
    private FollowUp followUp;
    private UserSnapshot handledBy;
    private UserSnapshot customer;
    private EngagementSnapshot engagement;

    public PhoneCallEntity(PhoneCall call) {
        BeanUtils.copyProperties(call, this, "id");
        followUp = call.getTask() == null ? null : call.getTask().followUp();
        id = call.getId().toString();
    }

    public PhoneCall toDomain() {
        PhoneCall call = new PhoneCall();
        BeanUtils.copyProperties(this, call, "id");
        call.setId(UUID.fromString(id));
        if (followUp != null) call.attachTask(followUp);
        return call;
    }
}
