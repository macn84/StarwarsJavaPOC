/**
 * GlobalExceptionHandlerTest.java
 *
 * Tests for GlobalExceptionHandler — the class that catches errors thrown
 * anywhere in a controller and converts them into clean JSON responses.
 *
 * These tests verify:
 *   - A SwapiException is turned into a JSON error body with the correct
 *     HTTP status code and message.
 *   - An unexpected RuntimeException (any ordinary Java error) is turned into
 *     a generic HTTP 500 response that does NOT leak the internal error message.
 *     (Leaking internal details to the browser is a security risk.)
 *
 * How the test setup works:
 *   - We reuse the same @WebMvcTest(SwapiProxyController.class) slice as
 *     SwapiProxyControllerTest. @RestControllerAdvice (GlobalExceptionHandler)
 *     is automatically loaded by @WebMvcTest, so we get real exception handling.
 *   - We deliberately trigger exceptions by configuring the MockBean SwapiClient
 *     to throw errors when called.
 *   - MockMvc lets us inspect the resulting HTTP response (status + body).
 */
package net.andrewnolan.starwars.exception;

import net.andrewnolan.starwars.controller.SwapiProxyController;
import net.andrewnolan.starwars.service.SwapiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SwapiProxyController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SwapiClient swapiClient;

    // =========================================================================
    // SwapiException handling
    // =========================================================================

    /**
     * When the browser requests an unknown resource (e.g. /api/dragons),
     * the controller throws SwapiException(400). GlobalExceptionHandler should
     * convert that into an HTTP 400 response with a JSON body containing
     * an "error" key.
     *
     * This is the most common real-world error path for this application.
     */
    @Test
    void handleSwapiException_returns400WithErrorBody_onBadResource() throws Exception {
        mockMvc.perform(get("/api/dragons"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").exists())
                .andExpect(jsonPath("$.error").value(containsString("dragons")));
    }

    /**
     * When SwapiClient throws a SwapiException with status 404 (e.g. the
     * requested item does not exist in swapi.dev), GlobalExceptionHandler should
     * forward that status and message to the browser.
     *
     * The browser can then show a "not found" message rather than a blank error.
     */
    @Test
    void handleSwapiException_returns404WithErrorBody_whenClientThrows404() throws Exception {
        when(swapiClient.fetchList(any(), any(), any()))
                .thenThrow(new SwapiException("Not found", 404));

        mockMvc.perform(get("/api/people"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").value("Not found"));
    }

    /**
     * GlobalExceptionHandler must pass through whatever status code is stored
     * in the SwapiException — not just 400 or 404. Here we test status 503
     * (Service Unavailable) to confirm that arbitrary codes are handled.
     */
    @Test
    void handleSwapiException_returns503WithErrorBody_whenClientThrows503() throws Exception {
        when(swapiClient.fetchList(any(), any(), any()))
                .thenThrow(new SwapiException("Service unavailable", 503));

        mockMvc.perform(get("/api/people"))
                .andExpect(status().is(503))
                .andExpect(jsonPath("$.error").value("Service unavailable"));
    }

    // =========================================================================
    // Unexpected exception handling
    // =========================================================================

    /**
     * When SwapiClient throws an unexpected RuntimeException (any bug or
     * unforeseen error), GlobalExceptionHandler should return HTTP 500 with
     * a generic message.
     *
     * The original exception message ("boom" in this case) must NOT appear
     * in the response — that would expose internal implementation details to
     * the browser, which is a security concern.
     */
    @Test
    void handleUnexpected_returns500WithGenericMessage_onRuntimeException() throws Exception {
        when(swapiClient.fetchList(any(), any(), any()))
                .thenThrow(new RuntimeException("boom"));

        mockMvc.perform(get("/api/people"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").value("An unexpected error occurred"));
    }

    /**
     * Security guard: confirm that the internal exception message does NOT
     * appear anywhere in the response body.
     *
     * If this test fails it means internal error details are leaking to
     * the browser, which could help an attacker understand the system internals.
     */
    @Test
    void handleUnexpected_bodyDoesNotContain_internalDetails() throws Exception {
        when(swapiClient.fetchList(any(), any(), any()))
                .thenThrow(new RuntimeException("super secret internal error message"));

        mockMvc.perform(get("/api/people"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value(not(containsString("super secret"))));
    }
}
