package es.upm.api.domain.ports.out.support;

public interface DocumentStorage {
    String upload(String fileReference, byte[] file);

    Content read(String fileReference);

    void delete(String fileReference);

    record Content(String filename, String contentType, byte[] bytes) {
    }
}
