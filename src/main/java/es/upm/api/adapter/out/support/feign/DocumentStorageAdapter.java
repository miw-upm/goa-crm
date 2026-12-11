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
    public String upload(String fileReference, byte[] pdf) {
        try {
            return support.upload(fileReference, new FormData(MediaType.APPLICATION_PDF_VALUE, "document.pdf", pdf));
        } catch (FeignException.Conflict exception) {
            throw new ConflictException("El documento ya existe.");
        } catch (FeignException.BadRequest exception) {
            throw new BadRequestException("PDF o referencia de documento incorrectos.");
        }
    }

    @Override
    public byte[] read(String fileReference) {
        try {
            return support.read(fileReference);
        } catch (FeignException.NotFound exception) {
            throw new NotFoundException("PDF no encontrado.");
        }
    }

    @Override
    public void delete(String fileReference) {
        support.delete(fileReference);
    }
}
