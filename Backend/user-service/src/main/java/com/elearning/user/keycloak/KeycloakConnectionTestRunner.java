package com.elearning.user.keycloak;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "app.keycloak.test-connection",
        havingValue = "true"
)
public class KeycloakConnectionTestRunner implements ApplicationRunner {

    private final KeycloakClient keycloakClient;
    private final String testPassword;

    public KeycloakConnectionTestRunner(
            KeycloakClient keycloakClient,
            @Value("${app.keycloak.test-password:}") String testPassword
    ) {
        this.keycloakClient = keycloakClient;
        this.testPassword = testPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (testPassword.isBlank()) {
            throw new IllegalStateException(
                    "KEYCLOAK_TEST_PASSWORD is not configured"
            );
        }

        String userId = keycloakClient.createUser(
                "keycloak.integration.test@example.com",
                "Keycloak",
                "IntegrationTest"
        );

        System.out.println("Keycloak test user created: " + userId);

        keycloakClient.setUserPassword(userId, testPassword);
        System.out.println("Keycloak test password configured.");

        keycloakClient.assignRealmRole(userId, "STUDENT");
        System.out.println("Keycloak STUDENT role assigned.");

        System.out.println("Keycloak Admin API test successful.");
    }
}