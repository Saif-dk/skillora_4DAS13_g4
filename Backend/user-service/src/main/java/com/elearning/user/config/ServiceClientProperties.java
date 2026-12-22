package com.elearning.user.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "app.service-token")
public class ServiceClientProperties {

    private long expirationSeconds = 300;
    private List<ClientConfig> clients = new ArrayList<>();

    @Data
    public static class ClientConfig {
        private String clientId;
        private String clientSecret;
        private String scope = "internal";
        private List<String> audiences = new ArrayList<>();
    }
}

