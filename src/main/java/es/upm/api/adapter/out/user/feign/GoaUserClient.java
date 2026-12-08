package es.upm.api.adapter.out.user.feign;

import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@FeignClient(name = "goa-user")
interface GoaUserClient {
    @GetMapping("/users")
    List<UserSnapshot> find(@RequestParam("customer") String customer, @RequestParam("role") String role,
                            @RequestParam("active") boolean active);

    @PostMapping("/users/batch")
    List<UserSnapshot> readByIds(@RequestBody List<UUID> ids);

    @GetMapping("/users/{idOrMobile}")
    UserSnapshot read(@PathVariable("idOrMobile") String idOrMobile);
}
