package es.upm.api.domain.services;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.crm.CustomerDocumentGateway;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.support.DocumentStorage;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class CustomerDocumentService {
    private final CustomerDocumentGateway documents;
    private final DocumentStorage storage;
    private final UserFinder users;
    private final EngagementFinder engagements;

    public CustomerDocument create(UUID customerId, UUID engagementId, String title, String summary, byte[] pdf, String employeeMobile) {
        String filename = slug(title);
        if (filename.isEmpty()) {
            throw new BadRequestException("El título debe contener letras o números.");
        }
        validateEngagement(customerId, engagementId);
        UserSnapshot customer = users.readCustomer(customerId);
        UserSnapshot employee = users.readEmployee(employeeMobile);
        String folder = slug(Objects.toString(customer.getFamilyName(), "") + " " + customer.getFirstName());
        String reference = storage.upload("clients/" + folder + "_" + customerId + "/" + filename + ".pdf", pdf);
        var document = new CustomerDocument(UUID.randomUUID(), customer, engagementId, title.strip(), summary.strip(), reference,
                Instant.now(), employee);
        documents.create(document);
        return document;
    }

    private void validateEngagement(UUID customerId, UUID engagementId) {
        if (engagementId != null && !engagements.readById(engagementId).includes(customerId)) {
            throw new BadRequestException("La hoja de encargo no corresponde al cliente.");
        }
    }

    private static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }

    public byte[] readPdf(UUID id) {
        return storage.read(documents.read(id).fileReference());
    }

    public List<CustomerDocument> find(CustomerDocumentFindCriteria criteria) {
        if (criteria.isEmpty()) {
            return List.of();
        }
        var found = documents.find(criteria);
        var ids = found.stream().flatMap(doc -> Stream.of(doc.customer().getId(), doc.createdBy().getId())).distinct().toList();
        var people = users.readByIds(ids).stream().collect(Collectors.toMap(UserSnapshot::getId, user -> user));
        return found.stream().map(doc -> new CustomerDocument(doc.id(), people.getOrDefault(doc.customer().getId(), doc.customer()),
                doc.engagementId(), doc.title(), doc.summary(), doc.fileReference(), doc.createdAt(),
                people.getOrDefault(doc.createdBy().getId(), doc.createdBy()))).toList();
    }

    public void update(UUID id, String title, String summary, boolean engagementProvided, UUID engagementId) {
        if (engagementId != null) {
            validateEngagement(documents.read(id).customer().getId(), engagementId);
        }
        documents.update(id, title.strip(), summary.strip(), engagementProvided, engagementId);
    }

    public void delete(UUID id) {
        storage.delete(documents.read(id).fileReference());
        documents.delete(id);
    }
}
