
package tn.esprit.skillora.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

    /**
     * Default ISO currency used when the Course service
     * does not specify a currency.
     */
    private String currency = "EUR";

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }
}
