package tn.esprit.examen.exception;

/** Traduite en HTTP 502 Bad Gateway par GlobalExceptionHandler. */
public class BadGatewayException extends RuntimeException {
    public BadGatewayException(String message) { super(message); }
}