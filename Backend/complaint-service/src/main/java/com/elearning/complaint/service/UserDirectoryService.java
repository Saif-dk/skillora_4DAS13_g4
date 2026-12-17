package com.elearning.complaint.service;

import com.elearning.complaint.client.UserClient;
import com.elearning.complaint.dto.AuthorSummary;
import com.elearning.complaint.dto.UserSummaryDto;
import com.elearning.complaint.exception.ForbiddenOperationException;
import com.elearning.complaint.exception.ResourceNotFoundException;
import com.elearning.complaint.exception.ServiceUnavailableException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class UserDirectoryService {

    private static final Logger log = LoggerFactory.getLogger(UserDirectoryService.class);

    private final UserClient userClient;

    public UserDirectoryService(UserClient userClient) {
        this.userClient = userClient;
    }

    public record AuthorLookupResult(AuthorSummary author, boolean authorAvailable) {
    }

    public UserSummaryDto validateActiveUser(String userId) {
        try {
            UserSummaryDto summary = userClient.getUserSummary(userId);
            if (summary == null || !"ACTIVE".equalsIgnoreCase(summary.status())) {
                throw new ForbiddenOperationException("Compte désactivé");
            }
            return summary;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Utilisateur introuvable");
        } catch (FeignException.Forbidden ex) {
            throw new ForbiddenOperationException("Compte désactivé");
        } catch (FeignException ex) {
            log.warn("user-service unreachable during validateActiveUser({}): status={} {}", userId, ex.status(), ex.getMessage());
            throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
        }
    }

    public AuthorLookupResult fetchAuthorOrFallback(String userId) {
        try {
            UserSummaryDto summary = userClient.getUserSummary(userId);
            if (summary == null) {
                return new AuthorLookupResult(null, false);
            }
            return new AuthorLookupResult(
                    new AuthorSummary(summary.id(), summary.fullName(), summary.email()),
                    true
            );
        } catch (Exception ex) {
            log.warn("Degraded mode for author lookup {}: {}", userId, ex.getMessage());
            return new AuthorLookupResult(null, false);
        }
    }

    public String checkUserServiceStatus(String probeUserId) {
        try {
            UserSummaryDto summary = userClient.getUserSummary(probeUserId);
            return summary != null ? "UP" : "DOWN";
        } catch (Exception ex) {
            log.warn("user-service health probe failed: {}", ex.getMessage());
            return "DOWN";
        }
    }
}
