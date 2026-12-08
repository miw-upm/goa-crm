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
                Map.of("description", "Normal", "priority", "NORMAL", "reviewDate", today.minusDays(1).toString()),
                Map.of("description", "Alta mañana", "priority", "HIGH", "reviewDate", today.plusDays(1).toString()),
                Map.of("description", "Alta hoy", "priority", "HIGH", "reviewDate", today.toString()),
                Map.of("description", "Baja", "priority", "LOW", "reviewDate", today.toString()));
        for (var fields : examples) {
            var input = new java.util.HashMap<>(fields);
            input.put("type", "Demanda");
            http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(input)
                    .exchange().expectStatus().is2xxSuccessful().expectBody().jsonPath("$.engagement").doesNotExist();
        }
        http.get().uri("/work-tasks").headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[?(@.task.type == 'Demanda')].task.description").isEqualTo(List.of("Alta hoy", "Alta mañana", "Normal", "Baja"))
                .jsonPath("$[?(@.task.type == 'Demanda')].task.daysUntilReview").isEqualTo(List.of(0, 1, -1, 0));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(examples.getFirst())
                .exchange().expectStatus().isBadRequest();
    }

    @Test
    void savedTypeIsSuggestedOnceAlongsideTypesFromCalls() {
        var input = Map.of("type", "Recurso", "description", "Preparar escrito", "reviewDate", "2027-01-15");
        for (int i = 0; i < 2; i++) {
            http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().is2xxSuccessful();
        }
        http.get().uri("/work-tasks/types").headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(String[].class).value(types ->
                        org.assertj.core.api.Assertions.assertThat(types).contains("Recurso", "Llamada telefónica")
                                .doesNotHaveDuplicates().isSorted());
    }

    @Test
    void filterPendingDocumentsByCustomerNameAndSurname() {
        http.get().uri("/work-tasks?status=PENDING&client={client}", "CLIEnte4 rom")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].task.description").isEqualTo("Comprobar la recepción de la nota simple");
        http.get().uri("/work-tasks?status=PENDING&client={client}", "Sin coincidencias")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(0);
    }

    @Test
    void rejectsUnrelatedLetterAndInvalidFollowUpDates() {
        var input = new java.util.HashMap<String, Object>(Map.of("customerId", CUSTOMER, "engagementId", EMPLOYEE,
                "type", "Documento", "description", "Confirmar", "reviewDate", "2027-01-15"));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
        input.put("engagementId", LETTER);
        input.put("dueDate", "2027-01-14");
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
    }
}
