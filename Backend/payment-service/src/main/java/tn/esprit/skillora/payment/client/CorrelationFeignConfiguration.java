package tn.esprit.skillora.payment.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import tn.esprit.skillora.payment.security.CorrelationIdContext;

public class CorrelationFeignConfiguration {

    @Bean
    RequestInterceptor correlationIdInterceptor() {
        return template -> template.header("X-Correlation-Id", CorrelationIdContext.currentOrNew());
    }
}
