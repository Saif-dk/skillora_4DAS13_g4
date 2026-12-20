package tn.esprit.examen.service;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.examen.client.CourseClient;
import tn.esprit.examen.client.CourseDto;
import tn.esprit.examen.exception.BadGatewayException;
import tn.esprit.examen.exception.BusinessException;
import tn.esprit.examen.exception.ConflictException;
import tn.esprit.examen.exception.ResourceNotFoundException;
import tn.esprit.examen.exception.ServiceUnavailableException;

/**
 * Appel synchrone vers le microservice Cours + traduction des erreurs distantes.
 *
 * 404 Feign                      -> 404 Not Found
 * cours ARCHIVED                 -> 409 Conflict
 * JSON illisible                 -> 502 Bad Gateway
 * service arrêté/absent d'Eureka -> 503 Service Unavailable
 */
@Service
@RequiredArgsConstructor
public class CourseCommunicationService {

    private static final Logger log = LoggerFactory.getLogger(CourseCommunicationService.class);

    private final CourseClient courseClient;

    public CourseDto verifierCours(String courseId) {
        Long id = parseId(courseId);
        CourseDto course;
        try {
            course = courseClient.findById(id);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Cours introuvable : " + courseId);
        } catch (DecodeException e) {
            log.error("Réponse illisible du service Cours pour courseId={}", courseId, e);
            throw new BadGatewayException("Réponse illisible du service Cours");
        } catch (RetryableException e) {
            // connexion refusée / timeout : l'instance est arrêtée ou injoignable
            log.error("Service Cours injoignable (courseId={}) : {}", courseId, e.getMessage());
            throw new ServiceUnavailableException("Service Cours indisponible");
        } catch (FeignException e) {
            // 503 du LoadBalancer = aucune instance enregistrée dans Eureka
            if (e.status() == 503 || e.status() <= 0) {
                throw new ServiceUnavailableException("Service Cours indisponible");
            }
            log.error("Réponse inattendue du service Cours : HTTP {}", e.status());
            throw new BadGatewayException("Réponse inattendue du service Cours (HTTP " + e.status() + ")");
        }

        if (course == null || course.id() == null) {
            throw new BadGatewayException("Réponse vide du service Cours");
        }
        if ("ARCHIVED".equalsIgnoreCase(course.status())) {
            throw new ConflictException("Le cours " + courseId + " est archivé : impossible d'y associer un examen");
        }
        return course;
    }

    private Long parseId(String courseId) {
        try {
            return Long.valueOf(courseId.trim());
        } catch (NumberFormatException | NullPointerException e) {
            throw new BusinessException("courseId invalide (identifiant numérique attendu) : " + courseId);
        }
    }
}