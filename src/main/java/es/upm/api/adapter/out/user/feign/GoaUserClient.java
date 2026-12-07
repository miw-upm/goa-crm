package es.upm.api.adapter.out.user.feign;

import es.upm.api.domain.model.external.UserSnapshot;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@FeignClient(name = "goa-user")
interface GoaUserClient {
    record User(UUID id, String firstName, String familyName, String mobile, String role, String city, Boolean active) {
        UserSnapshot snapshot() {
            return new UserSnapshot(id, firstName, familyName, mobile, "CUSTOMER".equals(role) ? city : null);
        }
    }

    @GetMapping("/users")
    List<User> find(@RequestParam("customer") String mobile);

    @GetMapping("/users/{key}")
    User read(@PathVariable("key") String key);
}
