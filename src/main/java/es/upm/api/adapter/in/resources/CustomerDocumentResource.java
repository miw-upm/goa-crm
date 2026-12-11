package es.upm.api.adapter.in.resources;

import es.upm.api.adapter.in.resources.dtos.CustomerDocumentCreationDto;
import es.upm.api.adapter.in.resources.dtos.CustomerDocumentUpdateDto;
import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;
import es.upm.api.domain.services.CustomerDocumentService;
import es.upm.miw.security.Security;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(CustomerDocumentResource.CUSTOMER_DOCUMENTS)
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class CustomerDocumentResource {
    public static final String CUSTOMER_DOCUMENTS = "/customer-documents";
    private final CustomerDocumentService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CustomerDocument create(@Valid @ModelAttribute CustomerDocumentCreationDto input, Principal employee) throws IOException {
        return service.create(input.customerId(), input.engagementId(), input.title(), input.summary(), input.file().getBytes(), employee.getName());
    }

    @GetMapping
    public List<CustomerDocument> find(@ModelAttribute CustomerDocumentFindCriteria criteria) {
        return service.find(criteria);
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> readPdf(@PathVariable UUID id) {
        byte[] pdf = service.readPdf(id);
        if (pdf == null || pdf.length == 0) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(pdf);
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
