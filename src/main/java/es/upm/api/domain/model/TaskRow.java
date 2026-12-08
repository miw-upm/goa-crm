package es.upm.api.domain.model;

import java.util.UUID;

public record TaskRow(Origin origin, String contactName, String phoneNumber, FollowUp followUp) {
    public enum Type { PHONE_CALL, WORK_TASK }
    public record Origin(Type type, UUID id, String title) {}

    public static TaskRow from(PhoneCall call) {
        return new TaskRow(new Origin(Type.PHONE_CALL, call.getId(), call.getTask().type()), call.getContactName(),
                call.getPhoneNumber(), call.getTask().followUp());
    }

    public static TaskRow from(WorkTask request) {
        return new TaskRow(new Origin(Type.WORK_TASK, request.id(), request.type()),
                request.customer() == null ? null : request.customer().fullName(),
                request.customer() == null ? null : request.customer().getMobile(), request.followUp());
    }
}
