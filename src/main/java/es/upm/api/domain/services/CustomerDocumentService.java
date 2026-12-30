package es.upm.api.domain.services;

import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.domain.model.criteria.CustomerDocumentFindCriteria;
import es.upm.api.domain.model.external.EngagementSnapshot;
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

    public CustomerDocument create(UUID customerId, UUID engagementId, String title, String summary, String folder,
                                   String extension, byte[] file, String employeeMobile) {
        String filename = slug(title);
        if (filename.isEmpty()) {
            throw new BadRequestException("El título debe contener letras o números.");
        }
        String subfolder = normalizeFolder(folder);
        var engagement = readEngagement(customerId, engagementId);
        UserSnapshot customer = users.readCustomer(customerId);
        UserSnapshot employee = users.readEmployee(employeeMobile);
        String customerFolder = slug(Objects.toString(customer.getFamilyName(), "") + " " + customer.getFirstName());
        String path = "clients/" + customerFolder + "_" + customerId + "/" + (subfolder == null ? "" : subfolder + "/");
        String reference = storage.upload(path + filename + "." + extension, file);
        var document = new CustomerDocument(UUID.randomUUID(), customer, engagement, title.strip(), summary.strip(),
                subfolder, reference, Instant.now(), employee);
        documents.create(document);
        return document;
    }

    private EngagementSnapshot readEngagement(UUID customerId, UUID engagementId) {
        if (engagementId == null) {
            return null;
        }
        var engagement = engagements.readById(engagementId);
        if (!engagement.includes(customerId)) {
            throw new BadRequestException("La hoja de encargo no corresponde al cliente.");
        }
        return engagement;
    }

    private static String normalizeFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return null;
        }
        String name = slug(folder);
        if (name.isEmpty() || folder.contains("/") || folder.contains("\\")) {
            throw new BadRequestException("Indique un nombre de carpeta sin separadores de ruta.");
        }
        if ("engagement-letters".equals(name)) {
            throw new BadRequestException("La carpeta engagement-letters está reservada para hojas de encargo.");
        }
        return name;
    }

    private static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }

    public DocumentStorage.Content readFile(UUID id) {
        return storage.read(documents.read(id).fileReference());
    }

    public List<String> findFolders(UUID customerId) {
        return documents.findFolders(customerId).stream().sorted().toList();
    }

    public List<CustomerDocument> find(CustomerDocumentFindCriteria criteria) {
        if (criteria.isEmpty()) {
            return List.of();
        }
        if (criteria.getFolder() != null && !criteria.getFolder().isBlank()) {
            String folder = slug(criteria.getFolder());
            if (folder.isEmpty()) {
                return List.of();
            }
            criteria.setFolder(folder);
        }
        var found = documents.find(criteria);
        var ids = found.stream().flatMap(doc -> Stream.of(doc.customer().getId(), doc.createdBy().getId())).distinct().toList();
        var people = users.readByIds(ids).stream().collect(Collectors.toMap(UserSnapshot::getId, user -> user));
        var engagementIds = found.stream().map(CustomerDocument::engagement).filter(Objects::nonNull)
                .map(EngagementSnapshot::getId).distinct().toList();
        var letters = engagements.readByIds(engagementIds).stream()
                .collect(Collectors.toMap(EngagementSnapshot::getId, letter -> letter));
        return found.stream().map(doc -> new CustomerDocument(doc.id(),
                people.getOrDefault(doc.customer().getId(), doc.customer()),
                doc.engagement() == null ? null : letters.getOrDefault(doc.engagement().getId(), doc.engagement()),
                doc.title(), doc.summary(), doc.folder(), doc.fileReference(), doc.createdAt(),
                people.getOrDefault(doc.createdBy().getId(), doc.createdBy()))).toList();
    }

    public void update(UUID id, String title, String summary, boolean engagementProvided, UUID engagementId) {
        if (engagementId != null) {
            readEngagement(documents.read(id).customer().getId(), engagementId);
        }
        documents.update(id, title.strip(), summary.strip(), engagementProvided, engagementId);
    }

    public void delete(UUID id) {
        storage.delete(documents.read(id).fileReference());
        documents.delete(id);
    }
}
