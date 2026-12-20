package tn.esprit.examen.event;

/**
 * Événement "ExamenPublie" : émis quand un examen passe au statut PUBLIE.
 * Les dates sont des chaînes ISO-8601 pour rester lisibles par tous les consommateurs.
 */
public record ExamenPublieEvent(
        String eventId,
        String eventType,
        String occurredAt,
        String examenId,
        String titre,
        String courseId,
        String teacherId,
        String dateExamen,
        int duree,
        double noteTotale,
        int nombreQuestions
) {
}