package es.upm.api.adapter.out.engagement.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import java.util.UUID;

@FeignClient(name = "goa-engagement")
interface GoaEngagementClient {
    record Client(UUID id) {}
    record Procedure(String title) {}
    record Letter(UUID id, Client owner, List<Client> attachments, List<Procedure> legalProcedures) {
        boolean includes(UUID customer) {
            return owner.id().equals(customer) || attachments != null && attachments.stream()
                    .anyMatch(client -> customer.equals(client.id()));
        }
    }

    @GetMapping("/engagement-letters")
    List<Letter> find(@RequestParam("client") String mobile, @RequestParam("opened") boolean opened,
                      @RequestParam("budgetOnly") boolean budgetOnly);
}
