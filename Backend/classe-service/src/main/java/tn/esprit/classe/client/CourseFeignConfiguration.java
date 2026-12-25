package tn.esprit.classe.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import tn.esprit.classe.service.InternalServiceTokenProvider;

public class CourseFeignConfiguration {

    @Bean
    RequestInterceptor internalServiceTokenInterceptor(
            InternalServiceTokenProvider tokenProvider) {

        return template ->
                template.header(
                        "Authorization",
                        "Bearer " + tokenProvider.getToken()
                );
    }
}