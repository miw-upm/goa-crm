package es.upm.api.adapter.out.support.feign;

import es.upm.api.domain.ports.out.support.DocumentStorage;
import es.upm.miw.exception.BadRequestException;
import es.upm.miw.exception.ConflictException;
import es.upm.miw.exception.NotFoundException;
import feign.FeignException;
import feign.form.FormData;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DocumentStorageAdapter implements DocumentStorage {
    private final GoaSupportClient support;

    @Override
    public String upload(String fileReference, byte[] file) {
        try {
            return support.upload(fileReference, new FormData(MediaType.APPLICATION_OCTET_STREAM_VALUE, filename(fileReference), file));
        } catch (FeignException.Conflict exception) {
            throw new ConflictException("El documento ya existe.");
        } catch (FeignException.BadRequest exception) {
            throw new BadRequestException("Extensión o referencia de documento no permitida.");
        }
    }

    @Override
    public Content read(String fileReference) {
        try {
            var response = support.read(fileReference);
            MediaType type = response.getHeaders().getContentType();
            return new Content(filename(fileReference), type == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : type.toString(),
                    response.getBody());
        } catch (FeignException.NotFound exception) {
            throw new NotFoundException("Documento no encontrado.");
        }
    }

    @Override
    public void delete(String fileReference) {
        support.delete(fileReference);
    }

    private static String filename(String fileReference) {
        return fileReference.substring(fileReference.lastIndexOf('/') + 1);
    }
}
