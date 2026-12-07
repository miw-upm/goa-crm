package es.upm.api.domain.model;

import es.upm.api.domain.model.external.UserSnapshot;

import java.time.Instant;
import java.time.LocalDate;

public record CallFollowUp(String task, UserSnapshot assignee, LocalDate followUpDate, LocalDate dueDate, Instant resolvedAt) {}
