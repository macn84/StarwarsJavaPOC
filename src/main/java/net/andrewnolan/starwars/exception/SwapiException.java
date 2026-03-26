/**
 * SwapiException.java
 *
 * This file defines a custom error type specifically for problems that occur
 * when communicating with the Star Wars API (swapi.dev).
 *
 * Why create a custom exception instead of using a standard Java one?
 *   - We need to carry an HTTP status code (like 404 or 500) alongside the
 *     error message, so that our error handler can send the correct status
 *     back to the browser.
 *   - Standard Java exceptions (like RuntimeException or IOException) do not
 *     have a status code field. By creating our own exception class we can
 *     bundle both pieces of information together neatly.
 *
 * Where this is thrown:
 *   - SwapiClient throws it when swapi.dev returns an error response.
 *   - SwapiProxyController throws it when the browser asks for a resource
 *     category that does not exist (e.g. "/api/dragons").
 *
 * Where this is caught:
 *   - GlobalExceptionHandler catches it and converts it into a JSON error
 *     message that is sent back to the browser.
 */
package net.andrewnolan.starwars.exception;

/**
 * A RuntimeException is a type of error that does not need to be declared in
 * method signatures with "throws". This makes the code less cluttered while
 * still allowing the exception to travel up the call stack until something
 * (GlobalExceptionHandler) catches it.
 */
public class SwapiException extends RuntimeException {

    /**
     * The HTTP status code to include in the response sent back to the browser.
     *
     * Common values:
     *   400 — Bad Request  (the browser asked for something invalid)
     *   404 — Not Found    (the requested item does not exist in swapi.dev)
     *   500 — Server Error (something unexpected went wrong on our side)
     *
     * Marked "final" because the status should never change after the exception
     * is created — it describes the error that already happened.
     */
    private final int status;

    /**
     * Creates a new SwapiException with a descriptive message and an HTTP status code.
     *
     * The message and status are set once when the exception is thrown and
     * never changed afterwards.
     *
     * @param message A human-readable description of what went wrong.
     *                This will be included in the JSON error response sent to the browser.
     * @param status  The HTTP status code that should accompany this error
     *                (e.g. 400, 404, 500).
     */
    public SwapiException(String message, int status) {
        // Pass the message up to RuntimeException so it is stored and accessible
        // via the standard getMessage() method that all exceptions have.
        super(message);
        this.status = status;
    }

    /**
     * Returns the HTTP status code stored in this exception.
     *
     * GlobalExceptionHandler calls this to know which status code to put
     * on the HTTP response it sends back to the browser.
     *
     * @return The HTTP status code (e.g. 400, 404, 500).
     */
    public int getStatus() {
        return status;
    }
}
