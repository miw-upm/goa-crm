package es.upm.api.domain.model;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record WorkTaskEntry(@JsonUnwrapped WorkTask task, TaskRow.Type originType) {}
