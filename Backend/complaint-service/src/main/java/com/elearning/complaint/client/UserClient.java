package com.elearning.complaint.client;

import com.elearning.complaint.dto.UserSummaryDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "USER-SERVICE")
public interface UserClient {

    @GetMapping("/api/v1/users/{id}/summary")
    UserSummaryDto getUserSummary(@PathVariable("id") String id);
}
