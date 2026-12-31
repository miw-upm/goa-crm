package es.upm.api.adapter.in.resources;

import es.upm.api.adapter.in.resources.dtos.CustomerDocumentCreationDto;
import es.upm.api.adapter.in.resources.dtos.CustomerDocumentUpdateDto;
import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;
import es.upm.api.domain.services.CustomerDocumentService;
import es.upm.miw.exception.BadRequestException;
import es.upm.miw.security.Security;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping(CustomerDocumentResource.CUSTOMER_DOCUMENTS)
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class CustomerDocumentResource {
    public static final String CUSTOMER_DOCUMENTS = "/customer-documents";
    private static final Set<String> PREVIEW_TYPES = Set.of("application/pdf", "image/jpeg", "image/png", "image/webp");
    private final CustomerDocumentService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CustomerDocument create(@Valid @ModelAttribute CustomerDocumentCreationDto input, Principal employee) throws IOException {
        String filename = input.file().getOriginalFilename();
        int dot = filename == null ? -1 : filename.lastIndexOf('.');
        String extension = dot > 0 ? filename.substring(dot + 1) : "";
        if (!extension.matches("[a-zA-Z0-9]+")) {
            throw new BadRequestException("Extensión de documento incorrecta.");
        }
        return service.create(input.customerId(), input.engagementId(), input.title(), input.summary(), input.folder(),
                extension.toLowerCase(Locale.ROOT), input.file().getBytes(), employee.getName());
    }

    @GetMapping
    public List<CustomerDocument> find(@ModelAttribute CustomerDocumentFindCriteria criteria) {
        return service.find(criteria);
    }

    @GetMapping("/folders")
    public List<String> findFolders(@RequestParam UUID customerId) {
        return service.findFolders(customerId);
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> readContent(@PathVariable UUID id) {
        var file = service.readFile(id);
        if (file.bytes() == null || file.bytes().length == 0) {
            return ResponseEntity.noContent().build();
        }
        var disposition = PREVIEW_TYPES.contains(file.contentType()) ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .body(file.bytes());
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable UUID id, @Valid @RequestBody CustomerDocumentUpdateDto input) {
        service.update(id, input.getTitle(), input.getSummary(), input.isEngagementProvided(), input.getEngagementId());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(Security.ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
