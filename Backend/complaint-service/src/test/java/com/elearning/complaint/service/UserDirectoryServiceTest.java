package com.elearning.complaint.service;

import com.elearning.complaint.client.UserClient;
import com.elearning.complaint.dto.UserSummaryDto;
import com.elearning.complaint.exception.ForbiddenOperationException;
import com.elearning.complaint.exception.ResourceNotFoundException;
import com.elearning.complaint.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDirectoryServiceTest {

    @Mock
    private UserClient userClient;

    private UserDirectoryService userDirectoryService;

    @BeforeEach
    void setUp() {
        userDirectoryService = new UserDirectoryService(userClient);
    }

    @Test
    void fetchAuthorOrFallback_returnsAuthor_whenUserServiceReturns200() {
        when(userClient.getUserSummary("u1")).thenReturn(
                new UserSummaryDto("u1", "Yassine Ben Ali", "etudiant1@test.com", "STUDENT", "ACTIVE")
        );

        UserDirectoryService.AuthorLookupResult result = userDirectoryService.fetchAuthorOrFallback("u1");

        assertThat(result.authorAvailable()).isTrue();
        assertThat(result.author()).isNotNull();
        assertThat(result.author().id()).isEqualTo("u1");
        assertThat(result.author().fullName()).isEqualTo("Yassine Ben Ali");
        assertThat(result.author().email()).isEqualTo("etudiant1@test.com");
    }

    @Test
    void fetchAuthorOrFallback_returnsNullAndFalse_whenUserServiceUnreachable() {
        Request req = Request.create(Request.HttpMethod.GET, "/api/v1/users/u1/summary",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(userClient.getUserSummary("u1"))
                .thenThrow(new RetryableException(503, "Connection refused", Request.HttpMethod.GET, (Long) null, req));

        UserDirectoryService.AuthorLookupResult result = userDirectoryService.fetchAuthorOrFallback("u1");

        assertThat(result.authorAvailable()).isFalse();
        assertThat(result.author()).isNull();
    }

    @Test
    void validateActiveUser_throwsForbidden_whenStatusInactive() {
        when(userClient.getUserSummary("u1")).thenReturn(
                new UserSummaryDto("u1", "Yassine Ben Ali", "etudiant1@test.com", "STUDENT", "INACTIVE")
        );

        assertThatThrownBy(() -> userDirectoryService.validateActiveUser("u1"))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("Compte désactivé");
    }

    @Test
    void validateActiveUser_throwsNotFound_whenUserServiceReturns404() {
        Request req = Request.create(Request.HttpMethod.GET, "/api/v1/users/u404/summary",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(userClient.getUserSummary("u404"))
                .thenThrow(new FeignException.NotFound("Not Found", req, null, Collections.emptyMap()));

        assertThatThrownBy(() -> userDirectoryService.validateActiveUser("u404"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validateActiveUser_throwsServiceUnavailable_whenUserServiceUnreachable() {
        Request req = Request.create(Request.HttpMethod.GET, "/api/v1/users/u1/summary",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        when(userClient.getUserSummary("u1"))
                .thenThrow(new RetryableException(503, "Timeout", Request.HttpMethod.GET, (Long) null, req));

        assertThatThrownBy(() -> userDirectoryService.validateActiveUser("u1"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("Service utilisateur temporairement indisponible");
    }
}
