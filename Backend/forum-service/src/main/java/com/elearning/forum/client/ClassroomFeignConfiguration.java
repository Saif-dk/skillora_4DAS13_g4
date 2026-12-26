package com.elearning.forum.client;

import com.elearning.forum.service.InternalServiceTokenProvider;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;

public class ClassroomFeignConfiguration {

    @Bean
    RequestInterceptor internalServiceTokenInterceptor(
            InternalServiceTokenProvider tokenProvider
    ) {
        return template ->
                template.header("Authorization", "Bearer " + tokenProvider.getToken());
    }
}