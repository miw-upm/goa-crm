package es.upm.api.domain.services;

import es.upm.miw.exception.BadRequestException;

import java.text.Normalizer;
import java.util.Locale;

final class CustomerDocumentFolder {
    private CustomerDocumentFolder() {
    }

    static String normalize(String folder) {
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

    static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }
}
