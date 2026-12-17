package tn.esprit.examen.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import tn.esprit.examen.client.ClasseClient;
import tn.esprit.examen.client.CourseClient;
import tn.esprit.examen.client.CourseDto;
import tn.esprit.examen.dto.ExamenRequest;
import tn.esprit.examen.event.ExamenDomainEvent;
import tn.esprit.examen.exception.BusinessException;
import tn.esprit.examen.exception.ForbiddenOperationException;
import tn.esprit.examen.exception.ResourceNotFoundException;
import tn.esprit.examen.exception.ServiceUnavailableException;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.StatutExamen;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.QuestionRepository;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExamenService {

    private final ExamenRepository examenRepository;
    private final QuestionRepository questionRepository;
    private final CourseClient courseClient;
    private final ClasseClient classeClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Value("${services.course.check-enabled:true}")
    private boolean courseCheckEnabled = true;

    @Value("${services.classe.check-enabled:true}")
    private boolean classeCheckEnabled = true;

    public void setCourseCheckEnabled(boolean courseCheckEnabled) {
        this.courseCheckEnabled = courseCheckEnabled;
    }

    public void setClasseCheckEnabled(boolean classeCheckEnabled) {
        this.classeCheckEnabled = classeCheckEnabled;
    }

    public Examen creerExamen(ExamenRequest r) {
        verifyCourseExists(r.getCourseId());
        Examen e = Examen.builder()
                .titre(r.getTitre())
                .description(r.getDescription())
                .dateExamen(r.getDateExamen())
                .duree(r.getDuree())
                .courseId(r.getCourseId())
                .teacherId(r.getTeacherId())
                .noteTotale(0)
                .statut(StatutExamen.BROUILLON)
                .build();
        return examenRepository.save(e);
    }

    public List<Examen> findAll() {
        return examenRepository.findAll();
    }

    public List<Examen> findByCourse(String courseId) {
        return examenRepository.findByCourseId(courseId);
    }

    public Examen findById(String id) {
        return examenRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Examen introuvable : " + id));
    }

    public Examen modifierExamen(String id, ExamenRequest r) {
        Examen e = findById(id);
        if (e.getStatut() == StatutExamen.PUBLIE) {
            throw new BusinessException("Un examen publié ne peut plus être modifié");
        }
        if (e.getStatut() == StatutExamen.DESACTIVE) {
            throw new BusinessException("Un examen désactivé ne peut plus être modifié");
        }
        verifyCourseExists(r.getCourseId());
        e.setTitre(r.getTitre());
        e.setDescription(r.getDescription());
        e.setDateExamen(r.getDateExamen());
        e.setDuree(r.getDuree());
        e.setCourseId(r.getCourseId());
        e.setTeacherId(r.getTeacherId());
        return examenRepository.save(e);
    }

    public Examen publierExamen(String id) {
        Examen e = findById(id);
        if (e.getStatut() == StatutExamen.PUBLIE) {
            throw new BusinessException("Examen déjà publié");
        }
        if (e.getStatut() == StatutExamen.DESACTIVE) {
            throw new BusinessException("Impossible de publier un examen désactivé");
        }
        if (questionRepository.findByExamenId(id).isEmpty()) {
            throw new BusinessException("Impossible de publier un examen sans question (1..*)");
        }
        e.setStatut(StatutExamen.PUBLIE);
        Examen saved = examenRepository.save(e);
        applicationEventPublisher.publishEvent(new ExamenDomainEvent(
                "exam.published",
                Map.of(
                        "examenId", saved.getId() != null ? saved.getId() : "",
                        "titre", saved.getTitre() != null ? saved.getTitre() : "",
                        "courseId", saved.getCourseId() != null ? saved.getCourseId() : "",
                        "teacherId", saved.getTeacherId() != null ? saved.getTeacherId() : "",
                        "statut", saved.getStatut().name()
                )
        ));
        return saved;
    }

    public void verifyStudentAccess(String examenId, String studentId) {
        Examen e = findById(examenId);
        if (e.getStatut() != StatutExamen.PUBLIE) {
            throw new ForbiddenOperationException("Examen indisponible ou désactivé");
        }
        if (!classeCheckEnabled) {
            return;
        }
        Long courseIdLong = parseCourseId(e.getCourseId());
        try {
            boolean active = classeClient.hasActiveEnrollment(courseIdLong, studentId);
            if (!active) {
                throw new ForbiddenOperationException("Accès refusé : inscription ACTIVE requise pour ce cours");
            }
        } catch (ForbiddenOperationException exception) {
            throw exception;
        } catch (FeignException exception) {
            if (exception.status() == 403) {
                throw new ForbiddenOperationException("Accès refusé ou compte désactivé");
            }
            throw new ServiceUnavailableException("Service classe temporairement indisponible");
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service classe temporairement indisponible");
        }
    }

    public void supprimerExamen(String id) {
        findById(id);
        questionRepository.deleteByExamenId(id);
        examenRepository.deleteById(id);
    }

    private void verifyCourseExists(String courseId) {
        if (!courseCheckEnabled) {
            return;
        }
        Long courseIdLong = parseCourseId(courseId);
        try {
            CourseDto course = courseClient.getCourseById(courseIdLong);
            if (course == null) {
                throw new ServiceUnavailableException("Service cours temporairement indisponible");
            }
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Cours introuvable");
            }
            if (exception.status() == 403) {
                throw new ForbiddenOperationException("Accès au cours refusé");
            }
            throw new ServiceUnavailableException("Service cours temporairement indisponible");
        } catch (ResourceNotFoundException | ForbiddenOperationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service cours temporairement indisponible");
        }
    }

    private Long parseCourseId(String courseId) {
        if (courseId == null || courseId.isBlank()) {
            throw new ResourceNotFoundException("Cours introuvable");
        }
        try {
            return Long.parseLong(courseId.trim());
        } catch (NumberFormatException ex) {
            throw new ResourceNotFoundException("Cours introuvable : " + courseId);
        }
    }
}
