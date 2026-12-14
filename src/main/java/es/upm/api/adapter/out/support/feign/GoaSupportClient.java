package es.upm.api.adapter.out.support.feign;

import feign.form.FormData;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "goa-support")
interface GoaSupportClient {
    String DOCUMENTS = "/documents";

    @PostMapping(value = DOCUMENTS, consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    String upload(@RequestPart("fileReference") String fileReference, @RequestPart("file") FormData file);

    @GetMapping(DOCUMENTS)
    ResponseEntity<byte[]> read(@RequestParam("fileReference") String fileReference);

    @DeleteMapping(DOCUMENTS)
    void delete(@RequestParam("fileReference") String fileReference);
}
