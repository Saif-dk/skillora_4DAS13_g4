package tn.esprit.examen.exception;

/** Traduite en HTTP 503 Service Unavailable par GlobalExceptionHandler. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) { super(message); }
}