package tn.esprit.skillora.payment.client;

import feign.Retryer;
import org.springframework.context.annotation.Bean;

public class RetryingGetFeignConfiguration extends CorrelationFeignConfiguration {

    @Bean
    Retryer safeGetRetryer() {
        return new Retryer.Default(100, 300, 2);
    }
}
