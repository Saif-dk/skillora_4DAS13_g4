package tn.esprit.skillora.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "skillora-user-service", configuration = CorrelationFeignConfiguration.class)
public interface UserServiceClient {

    @PostMapping("/api/v1/auth/service-token")
    ServiceTokenResponse issueServiceToken(@RequestBody ServiceTokenRequest request);
}
