package tn.esprit.classe.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.classe.client.UserClient;
import tn.esprit.classe.client.UserSummaryDto;
import tn.esprit.classe.exception.ForbiddenOperationException;
import tn.esprit.classe.exception.ResourceNotFoundException;
import tn.esprit.classe.exception.ServiceUnavailableException;

@Service
@RequiredArgsConstructor
public class UserDirectoryService {

    private final UserClient userClient;

    @Value("${services.users.check-enabled:true}")
    private boolean userCheckEnabled = true;

    public void setUserCheckEnabled(boolean userCheckEnabled) {
        this.userCheckEnabled = userCheckEnabled;
    }

    public UserSummaryDto fetchActiveUser(String userId) {
        try {
            UserSummaryDto summary = userClient.getSummary(userId);
            if (summary == null) {
                throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
            }
            if (!"ACTIVE".equalsIgnoreCase(summary.status())) {
                throw new ForbiddenOperationException("Compte désactivé");
            }
            return summary;
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Utilisateur introuvable");
            }
            if (exception.status() == 403) {
                throw new ForbiddenOperationException("Accès utilisateur refusé");
            }
            throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
        } catch (ForbiddenOperationException | ResourceNotFoundException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
        }
    }

    public void verifyStudentActive(String userId) {
        if (!userCheckEnabled) {
            return;
        }
        UserSummaryDto summary = fetchActiveUser(userId);
        if (!"STUDENT".equalsIgnoreCase(summary.role())) {
            throw new ForbiddenOperationException("Seul un compte STUDENT actif peut s'inscrire à une classe");
        }
    }

    public void verifyTeacherOrAdmin(String userId) {
        if (!userCheckEnabled) {
            return;
        }
        UserSummaryDto summary = fetchActiveUser(userId);
        if (!"TEACHER".equalsIgnoreCase(summary.role()) && !"ADMIN".equalsIgnoreCase(summary.role())) {
            throw new ForbiddenOperationException("Rôle TEACHER ou ADMIN requis pour gérer une classe");
        }
    }
}
