package tn.esprit.examen.exception;

/** Traduite en HTTP 409 Conflict par GlobalExceptionHandler. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}