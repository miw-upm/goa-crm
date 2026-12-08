package es.upm.api.functionaltests;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

class DocumentRequestResourceFT extends CrmResourceTestSupport {
    @Test
    void filterPendingDocumentsByCustomerNameAndSurname() {
        http.get().uri("/document-requests?status=PENDING&client={client}", "CLIEnte4 rom")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].documentName").isEqualTo("Nota simple");
        http.get().uri("/document-requests?status=PENDING&client={client}", "Sin coincidencias")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(0);
    }

    @Test
    void rejectsUnrelatedLetterAndInvalidFollowUpDates() {
        var input = new java.util.HashMap<String, Object>(Map.of("customerId", CUSTOMER, "engagementId", EMPLOYEE,
                "documentName", "Nota simple", "requestedFrom", "Registro",
                "followUp", Map.of("task", "Confirmar", "followUpDate", "2027-01-15")));
        http.post().uri("/document-requests").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
        input.put("engagementId", LETTER);
        input.put("followUp", Map.of("task", "Confirmar", "followUpDate", "2027-01-15", "dueDate", "2027-01-14"));
        http.post().uri("/document-requests").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
    }
}
