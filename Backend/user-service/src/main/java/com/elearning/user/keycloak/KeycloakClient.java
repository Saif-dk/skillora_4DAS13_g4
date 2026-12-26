package com.elearning.user.keycloak;

import com.elearning.user.keycloak.dto.KeycloakTokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import com.elearning.user.keycloak.dto.KeycloakUserRepresentation;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClientResponseException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpMethod;
@Component
public class KeycloakClient {

    private final RestClient restClient;
    private final String serverUrl;
    private final String realm;
    private final String clientId;
    private final String clientSecret;

    private volatile String accessToken;
    private volatile long tokenExpiresAt;

    public KeycloakClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.keycloak.server-url}") String serverUrl,
            @Value("${app.keycloak.realm}") String realm,
            @Value("${app.keycloak.client-id}") String clientId,
            @Value("${app.keycloak.client-secret}") String clientSecret
    ) {
        this.restClient = restClientBuilder.build();
        this.serverUrl = serverUrl;
        this.realm = realm;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    private synchronized String getAccessToken() {
        long now = System.currentTimeMillis();

        if (accessToken != null && now < tokenExpiresAt - 30_000) {
            return accessToken;
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        KeycloakTokenResponse response = restClient.post()
                .uri(serverUrl + "/realms/" + realm
                        + "/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(KeycloakTokenResponse.class);

        if (response == null || response.accessToken() == null
                || response.expiresIn() <= 0) {
            throw new IllegalStateException(
                    "Unable to obtain Keycloak admin access token"
            );
        }

        accessToken = response.accessToken();
        tokenExpiresAt = now + response.expiresIn() * 1000;

        return accessToken;
    }
    public String createUser(
            String email,
            String firstName,
            String lastName
    )  {
        KeycloakUserRepresentation user = new KeycloakUserRepresentation(
                null,
                email,
                email,
                firstName,
                lastName,
                true,
                false,
                List.of()
        );

        URI location = restClient.post()
                .uri(serverUrl + "/admin/realms/" + realm + "/users")
                .header("Authorization", "Bearer " + getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(user)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                    throw new IllegalStateException(
                            "Keycloak rejected user creation: HTTP "
                                    + response.getStatusCode()
                    );
                })
                .toBodilessEntity()
                .getHeaders()
                .getLocation();

        if (location == null) {
            throw new IllegalStateException(
                    "Keycloak created the user but did not return a user location"
            );
        }

        String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
    public void setUserPassword(String keycloakUserId, String password) {
        Map<String, Object> passwordCredential = Map.of(
                "type", "password",
                "value", password,
                "temporary", false
        );

        restClient.put()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/users/" + keycloakUserId + "/reset-password")
                .header("Authorization", "Bearer " + getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(passwordCredential)
                .retrieve()
                .toBodilessEntity();
    }
    public void assignRealmRole(String keycloakUserId, String roleName) {
        Map<String, Object> role = restClient.get()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/roles/" + roleName)
                .header("Authorization", "Bearer " + getAccessToken())
                .retrieve()
                .body(Map.class);

        if (role == null || role.isEmpty()) {
            throw new IllegalStateException(
                    "Keycloak realm role not found: " + roleName
            );
        }

        restClient.post()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/users/" + keycloakUserId + "/role-mappings/realm")
                .header("Authorization", "Bearer " + getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(role))
                .retrieve()
                .toBodilessEntity();
    }
    public void setUserEnabled(String keycloakUserId, boolean enabled) {
        Map<String, Object> userUpdate = Map.of(
                "enabled", enabled
        );

        restClient.put()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/users/" + keycloakUserId)
                .header("Authorization", "Bearer " + getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(userUpdate)
                .retrieve()
                .toBodilessEntity();
    }
    public void removeRealmRole(String keycloakUserId, String roleName) {
        Map<String, Object> role = restClient.get()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/roles/" + roleName)
                .header("Authorization", "Bearer " + getAccessToken())
                .retrieve()
                .body(Map.class);

        if (role == null || role.isEmpty()) {
            throw new IllegalStateException(
                    "Keycloak realm role not found: " + roleName
            );
        }

        restClient.method(HttpMethod.DELETE)
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/users/" + keycloakUserId
                        + "/role-mappings/realm")
                .header("Authorization", "Bearer " + getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(role))
                .retrieve()
                .toBodilessEntity();
    }
    public void deleteUser(String keycloakUserId) {
        restClient.delete()
                .uri(serverUrl + "/admin/realms/" + realm
                        + "/users/" + keycloakUserId)
                .header("Authorization", "Bearer " + getAccessToken())
                .retrieve()
                .toBodilessEntity();
    }
    public void testConnection() {
        getAccessToken();
    }
}