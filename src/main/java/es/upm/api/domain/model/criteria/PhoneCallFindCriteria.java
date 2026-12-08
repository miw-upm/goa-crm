package es.upm.api.domain.model.criteria;

import java.time.LocalDate;
import java.util.UUID;

public record PhoneCallFindCriteria(String client, LocalDate fromDate, UUID taskId) {
}
