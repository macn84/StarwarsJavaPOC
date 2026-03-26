/**
 * SwapiExceptionTest.java
 *
 * Tests for the SwapiException class.
 *
 * SwapiException is a simple value-carrying exception — its only job is to
 * store a message and an HTTP status code and give them back when asked.
 * These tests confirm that the constructor stores values correctly and that
 * the class really is an unchecked (Runtime) exception.
 *
 * No Spring context is needed here — these are plain Java unit tests.
 * They run fast (no server startup) and have no external dependencies.
 */
package net.andrewnolan.starwars.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SwapiExceptionTest {

    /**
     * The most basic check: create an exception with a message and status,
     * then verify both values come back unchanged.
     *
     * If this fails, nothing else in the error-handling chain will work
     * correctly because GlobalExceptionHandler reads these two values
     * directly from the exception.
     */
    @Test
    void constructor_storesMessageAndStatus() {
        SwapiException ex = new SwapiException("Not found", 404);

        assertThat(ex.getMessage()).isEqualTo("Not found");
        assertThat(ex.getStatus()).isEqualTo(404);
    }

    /**
     * Verify that a 400 (Bad Request) status round-trips correctly.
     *
     * 400 is thrown when the browser asks for an unknown resource category
     * (e.g. /api/dragons). We want to be sure the status is preserved exactly.
     */
    @Test
    void getStatus_returns400_whenConstructedWith400() {
        SwapiException ex = new SwapiException("Bad request", 400);

        assertThat(ex.getStatus()).isEqualTo(400);
    }

    /**
     * Verify that a 500 (Internal Server Error) status round-trips correctly.
     *
     * 500 is used as the fallback status when the upstream SWAPI response
     * cannot be parsed. We want the status to reach GlobalExceptionHandler intact.
     */
    @Test
    void getStatus_returns500_whenConstructedWith500() {
        SwapiException ex = new SwapiException("SWAPI request failed", 500);

        assertThat(ex.getStatus()).isEqualTo(500);
    }

    /**
     * Confirm that SwapiException is a RuntimeException (an "unchecked" exception).
     *
     * This matters because unchecked exceptions do not need to be declared with
     * "throws" in every method signature. If this were a checked exception instead,
     * every controller method and service method would need to declare it, which
     * would make the code much more verbose and cluttered.
     */
    @Test
    void extendsRuntimeException() {
        SwapiException ex = new SwapiException("test", 400);

        assertThat(ex).isInstanceOf(RuntimeException.class);
    }
}
