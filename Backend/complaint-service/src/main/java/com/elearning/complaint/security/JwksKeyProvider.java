package com.elearning.complaint.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class JwksKeyProvider {

    public static class JwksUnavailableException extends RuntimeException {
        public JwksUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration DEFAULT_MIN_REFRESH_INTERVAL = Duration.ofSeconds(5);
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(2);

    private final String jwksUri;
    private final Duration minForceRefreshInterval;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();

    private volatile Map<String, RSAPublicKey> cachedKeys = Map.of();
    private volatile Instant lastRefresh = Instant.EPOCH;

    public JwksKeyProvider(String jwksUri) {
        this(jwksUri, DEFAULT_MIN_REFRESH_INTERVAL);
    }

    public JwksKeyProvider(String jwksUri, Duration minForceRefreshInterval) {
        this.jwksUri = jwksUri;
        this.minForceRefreshInterval = minForceRefreshInterval;
    }

    public RSAPublicKey getKey(String kid) {
        if (Instant.now().isAfter(lastRefresh.plus(CACHE_TTL)) || cachedKeys.isEmpty()) {
            refresh();
        }
        RSAPublicKey key = resolveKey(kid);
        if (key == null && refreshIfOlderThan(minForceRefreshInterval)) {
            key = resolveKey(kid);
        }
        return key;
    }

    /**
     * Forces a JWKS cache refresh after a signature verification failure
     * (e.g. key rotation reusing the same kid), subject to a minimum cooldown
     * so forged tokens cannot hammer the JWKS endpoint.
     *
     * @return true if the cache was actually refreshed from the JWKS endpoint
     */
    public boolean refreshOnSignatureFailure() {
        return refreshIfOlderThan(minForceRefreshInterval);
    }

    private synchronized boolean refreshIfOlderThan(Duration minAge) {
        if (!cachedKeys.isEmpty() && Instant.now().isBefore(lastRefresh.plus(minAge))) {
            return false;
        }
        Instant before = lastRefresh;
        refresh();
        return !lastRefresh.equals(before);
    }

    private RSAPublicKey resolveKey(String kid) {
        Map<String, RSAPublicKey> snapshot = cachedKeys;
        if (kid != null && snapshot.containsKey(kid)) {
            return snapshot.get(kid);
        }
        return kid == null && snapshot.size() == 1
                ? snapshot.values().iterator().next()
                : null;
    }

    private synchronized void refresh() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(jwksUri))
                    .timeout(HTTP_TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new JwksUnavailableException("JWKS endpoint returned HTTP " + response.statusCode(), null);
            }
            JsonNode keysNode = objectMapper.readTree(response.body()).get("keys");
            if (keysNode == null || !keysNode.isArray()) {
                throw new JwksUnavailableException("Invalid JWKS document: missing keys array", null);
            }
            Map<String, RSAPublicKey> parsed = new HashMap<>();
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            for (JsonNode node : keysNode) {
                if (!"RSA".equals(node.path("kty").asText())) {
                    continue;
                }
                String keyId = node.path("kid").asText(null);
                String n = node.path("n").asText(null);
                String e = node.path("e").asText(null);
                if (n == null || e == null) {
                    continue;
                }
                RSAPublicKeySpec spec = new RSAPublicKeySpec(
                        new BigInteger(1, Base64.getUrlDecoder().decode(n)),
                        new BigInteger(1, Base64.getUrlDecoder().decode(e)));
                parsed.put(keyId != null ? keyId : "default", (RSAPublicKey) keyFactory.generatePublic(spec));
            }
            if (parsed.isEmpty()) {
                throw new JwksUnavailableException("JWKS document contains no usable RSA keys", null);
            }
            this.cachedKeys = Map.copyOf(parsed);
            this.lastRefresh = Instant.now();
        } catch (JwksUnavailableException ex) {
            if (cachedKeys.isEmpty()) {
                throw ex;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (cachedKeys.isEmpty()) {
                throw new JwksUnavailableException("Interrupted while fetching JWKS", ex);
            }
        } catch (Exception ex) {
            if (cachedKeys.isEmpty()) {
                throw new JwksUnavailableException("Unable to fetch JWKS from " + jwksUri, ex);
            }
        }
    }
}

