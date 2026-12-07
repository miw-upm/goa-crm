package es.upm.api.domain.model.criteria;

import java.time.LocalDate;

public record PhoneCallFindCriteria(String client, LocalDate fromDate) {}
