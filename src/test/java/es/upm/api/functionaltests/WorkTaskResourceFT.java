package es.upm.api.functionaltests;

import es.upm.api.domain.model.PhoneCall;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.mongodb.client.model.Filters.eq;
import static org.assertj.core.api.Assertions.assertThat;

class WorkTaskResourceFT extends CrmResourceTestSupport {
    @Autowired
    MongoTemplate mongo;

    @Test
    void externalReferencesAreStoredOnlyAsStringIds() {
        var fields = Map.of("description", "Confirmar cita", "reviewDate", "2027-01-15");
        Call call = create(Map.of("phoneNumber", "666123666", "reason", "EXISTING_ENGAGEMENT",
                "engagementId", LETTER, "summary", "Consulta", "task", fields));
        var stored = mongo.getCollection("phoneCallEntity").find(eq("_id", call.id().toString())).first();
        assertThat(stored).containsEntry("customerId", CUSTOMER).containsEntry("handledById", EMPLOYEE)
                .containsEntry("engagementId", LETTER).doesNotContainKeys("customer", "handledBy", "engagement", "contactName");
        assertThat(stored).doesNotContainKey("task").containsEntry("taskId", call.task().id().toString());
        assertThat(mongo.getCollection("taskEntity").find(eq("_id", stored.getString("taskId"))).first()).containsEntry("assigneeId", EMPLOYEE)
                .containsEntry("customerId", CUSTOMER).containsEntry("engagementId", LETTER)
                .doesNotContainKeys("assignee", "customer", "engagement");
        var independent = mongo.getCollection("taskEntity").find(eq("_id", "aaaaaaaa-bbbb-cccc-dddd-eeeeffff0002")).first();
        assertThat(independent).containsEntry("type", "Documento").containsKeys("assigneeId", "customerId", "engagementId")
                .doesNotContainKeys("task", "assignee", "customer", "engagement");
        var result = reread(call);
        assertThat(result.customer().getFirstName()).isEqualTo("Ana");
        assertThat(result.handledBy().getMobile()).isEqualTo("6");
        assertThat(result.task().engagement().getProcedureTitles()).containsExactly("Herencia");
    }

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
        http.get().uri("/tasks").headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[?(@.type == 'Demanda')].description").isEqualTo(List.of("Alta hoy", "Alta mañana", "Normal", "Baja"))
                .jsonPath("$[?(@.type == 'Demanda')].daysUntilReview").isEqualTo(List.of(0, 1, -1, 0));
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
        http.get().uri("/tasks/team?employeeId=aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c&status=PENDING&client={client}", "CLIEnte4 rom")
                .headers(h -> h.setBearerAuth("manager")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].description").isEqualTo("Comprobar la recepción de la nota simple");
        http.get().uri("/tasks/team?employeeId=aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c&status=PENDING&client={client}", "Sin coincidencias")
                .headers(h -> h.setBearerAuth("manager")).exchange().expectStatus().isOk().expectBody()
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
