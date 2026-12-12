package es.upm.api.adapter.out.engagement.feign;

import es.upm.api.domain.model.external.EngagementSnapshot;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@FeignClient(name = "goa-engagement")
interface GoaEngagementClient {
    @PostMapping("/engagement-letters/batch")
    List<EngagementSnapshot> readByIds(@RequestBody List<UUID> ids);

    @GetMapping("/engagement-letters/{id}")
    EngagementSnapshot read(@PathVariable("id") UUID id);

    @GetMapping("/engagement-letters")
    List<EngagementSnapshot> find(@RequestParam("client") String mobile, @RequestParam("opened") boolean opened,
                                  @RequestParam("budgetOnly") boolean budgetOnly);
}
