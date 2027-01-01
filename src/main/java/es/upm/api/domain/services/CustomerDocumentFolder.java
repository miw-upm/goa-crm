package es.upm.api.domain.services;

import es.upm.miw.exception.BadRequestException;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

final class CustomerDocumentFolder {
    private CustomerDocumentFolder() {
    }

    static String normalize(String folder) {
        if (folder == null || folder.isBlank()) {
            return null;
        }
        String[] segments = folder.split("/", -1);
        for (int i = 0; i < segments.length; i++) {
            String name = slug(segments[i]);
            if (name.isEmpty() || segments[i].contains("\\")) {
                throw new BadRequestException("Indique una carpeta válida en cada nivel y use / como separador.");
            }
            if ("engagement-letters".equals(name)) {
                throw new BadRequestException("La carpeta engagement-letters está reservada para hojas de encargo.");
            }
            segments[i] = name;
        }
        return String.join("/", segments);
    }

    static String slugPath(String folder) {
        return Arrays.stream(folder.split("/", -1)).map(CustomerDocumentFolder::slug).collect(Collectors.joining("/"));
    }

    static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }
}
