/**
 * GlobalExceptionHandler.java
 *
 * This file acts as a safety net for the entire application.
 *
 * Whenever anything goes wrong inside a controller — whether it is a request
 * for an unknown resource, a failed call to swapi.dev, or a completely
 * unexpected bug — the error eventually reaches this class. Its job is to
 * catch those errors and convert them into clean, sensible JSON responses
 * that the browser can understand, instead of letting the raw Java error
 * message (or a blank page) reach the user.
 *
 * Think of it like a customer service desk: no matter what problem arises,
 * the customer (browser) always gets a polite, formatted response rather than
 * a confusing crash dump.
 *
 * Two kinds of errors are handled here:
 *   1. SwapiException — errors we anticipated and threw on purpose, carrying
 *      a specific status code and message.
 *   2. Any other Exception — unexpected errors we did not predict. These are
 *      always reported as "500 Internal Server Error" with a generic message
 *      (to avoid leaking internal details to the browser).
 */
package net.andrewnolan.starwars.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * @RestControllerAdvice is a Spring annotation that marks this class as a
 * global interceptor for errors thrown by any @RestController in the application.
 * Without this annotation, Spring would not know to route exceptions here.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles any SwapiException thrown anywhere in the application.
     *
     * This method is called automatically by Spring whenever a SwapiException
     * travels up uncaught through the call stack. It builds a JSON response like:
     *
     *   { "error": "Not found" }
     *
     * ...and sends it back to the browser with whatever HTTP status code was
     * stored in the exception (e.g. 400, 404, 500).
     *
     * Using Map.of("error", ...) is a concise way to create a one-entry map
     * that Jackson (the JSON library) will serialise as a JSON object with a
     * single "error" key.
     *
     * @param ex The SwapiException that was thrown. Spring passes it here automatically.
     * @return An HTTP response whose body is a JSON error object and whose
     *         status code matches the one stored in the exception.
     */
    @ExceptionHandler(SwapiException.class)
    public ResponseEntity<Map<String, String>> handleSwapiException(SwapiException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getMessage()));
    }

    /**
     * Handles any other unexpected exception that was not caught elsewhere.
     *
     * This is the last line of defence. If a bug or an unforeseen situation
     * causes any Java exception other than SwapiException to escape a controller,
     * this method catches it and returns a generic 500 error response:
     *
     *   { "error": "An unexpected error occurred" }
     *
     * We deliberately return a vague message here — we do not want to expose
     * internal Java error details (like stack traces or class names) to the
     * browser, as that could be a security risk.
     *
     * @param ex The unexpected exception. We receive it but do not use its message
     *           directly in the response (for security reasons).
     * @return An HTTP 500 response with a generic JSON error body.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        return ResponseEntity.status(500)
                .body(Map.of("error", "An unexpected error occurred"));
    }
}
