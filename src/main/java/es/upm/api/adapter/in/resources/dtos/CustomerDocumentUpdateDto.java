package es.upm.api.adapter.in.resources.dtos;

import jakarta.validation.constraints.NotBlank;

public record CustomerDocumentUpdateDto(@NotBlank String title, @NotBlank String summary) {
}
