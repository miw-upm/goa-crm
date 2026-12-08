package es.upm.api.domain.model;

import java.util.UUID;

public record TaskRow(Origin origin, String contactName, String phoneNumber, FollowUp followUp) {
    public enum Type { PHONE_CALL, DOCUMENT_REQUEST }
    public record Origin(Type type, UUID id, String title) {}

    public static TaskRow from(PhoneCall call) {
        String title = call.getDirection() == CallDirection.OUTGOING ? "Llamada saliente" : "Llamada entrante";
        return new TaskRow(new Origin(Type.PHONE_CALL, call.getId(), title), call.getContactName(),
                call.getPhoneNumber(), call.getFollowUp());
    }

    public static TaskRow from(DocumentRequest request) {
        return new TaskRow(new Origin(Type.DOCUMENT_REQUEST, request.id(), "Petición de documento oficial"),
                request.customer().fullName(), request.customer().getMobile(), request.followUp());
    }
}
