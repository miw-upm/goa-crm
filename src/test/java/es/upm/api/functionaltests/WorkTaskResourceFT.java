package es.upm.api.functionaltests;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import es.upm.api.domain.model.PhoneCall;

class WorkTaskResourceFT extends CrmResourceTestSupport {
    @Test
    void tasksWithoutEngagementAreSortedByPriorityThenReviewDate() {
        var today = LocalDate.now(PhoneCall.OFFICE_ZONE);
        var examples = List.of(
                Map.of("task", "Normal", "priority", "NORMAL", "followUpDate", today.minusDays(1).toString()),
                Map.of("task", "Alta mañana", "priority", "HIGH", "followUpDate", today.plusDays(1).toString()),
                Map.of("task", "Alta hoy", "priority", "HIGH", "followUpDate", today.toString()),
                Map.of("task", "Baja", "priority", "LOW", "followUpDate", today.toString()));
        for (var followUp : examples) {
            http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of("type", "Demanda", "followUp", followUp))
                    .exchange().expectStatus().is2xxSuccessful().expectBody().jsonPath("$.engagement").doesNotExist();
        }
        http.get().uri("/work-tasks").headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[?(@.type == 'Demanda')].followUp.task").isEqualTo(List.of("Alta hoy", "Alta mañana", "Normal", "Baja"))
                .jsonPath("$[?(@.type == 'Demanda')].followUp.daysUntilReview").isEqualTo(List.of(0, 1, -1, 0));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("followUp", examples.getFirst()))
                .exchange().expectStatus().isBadRequest();
    }

    @Test
    void filterPendingDocumentsByCustomerNameAndSurname() {
        http.get().uri("/work-tasks?status=PENDING&client={client}", "CLIEnte4 rom")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].documentName").isEqualTo("Nota simple");
        http.get().uri("/work-tasks?status=PENDING&client={client}", "Sin coincidencias")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(0);
    }

    @Test
    void rejectsUnrelatedLetterAndInvalidFollowUpDates() {
        var input = new java.util.HashMap<String, Object>(Map.of("customerId", CUSTOMER, "engagementId", EMPLOYEE,
                "type", "Documento",
                "followUp", Map.of("task", "Confirmar", "followUpDate", "2027-01-15")));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
        input.put("engagementId", LETTER);
        input.put("followUp", Map.of("task", "Confirmar", "followUpDate", "2027-01-15", "dueDate", "2027-01-14"));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
    }
}
