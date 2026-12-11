package es.upm.api.domain.ports.out.support;

public interface DocumentStorage {
    String upload(String fileReference, byte[] pdf);

    byte[] read(String fileReference);

    void delete(String fileReference);
}
