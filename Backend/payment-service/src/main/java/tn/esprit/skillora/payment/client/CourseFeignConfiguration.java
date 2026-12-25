
package tn.esprit.skillora.payment.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import tn.esprit.skillora.payment.service.InternalServiceTokenProvider;

public class CourseFeignConfiguration extends RetryingGetFeignConfiguration {

    @Bean
    RequestInterceptor internalServiceTokenInterceptor(
            InternalServiceTokenProvider tokenProvider
    ) {
        return template ->
                template.header("Authorization", "Bearer " + tokenProvider.getToken());
    }
}
