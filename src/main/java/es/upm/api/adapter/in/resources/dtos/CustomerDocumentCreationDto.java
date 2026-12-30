package es.upm.api.adapter.in.resources.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public record CustomerDocumentCreationDto(@NotNull UUID customerId, UUID engagementId, @NotBlank String title,
                                          @NotBlank String summary, String folder, @NotNull MultipartFile file) {
}
