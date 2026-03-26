/**
 * SwapiClientTest.java
 *
 * Tests for the SwapiClient service — the class that makes HTTP calls to
 * the external Star Wars API (swapi.dev).
 *
 * IMPORTANT: These tests never make real network requests. Instead, Spring's
 * MockRestServiceServer acts as a stand-in for swapi.dev: we tell it what
 * request to expect and what response to send back, and it intercepts the
 * real HTTP call before it leaves the machine.
 *
 * How the test setup works:
 *   - @RestClientTest(SwapiClient.class) starts a minimal Spring context
 *     that contains only SwapiClient and the MockRestServiceServer infrastructure.
 *     No web server, no controller, no database — just the one class under test.
 *   - @TestPropertySource overrides swapi.base-url so no real URL is used.
 *   - Spring injects MockRestServiceServer into this test class automatically.
 *   - Spring also injects the real SwapiClient instance (wired to the mock server).
 *
 * Test structure:
 *   - Each test uses server.expect(...) to declare what request it anticipates.
 *   - It then calls SwapiClient and asserts what comes back.
 *   - server.verify() at the end of each test confirms the expected request
 *     was actually made (catches cases where the code never calls the API at all).
 */
package net.andrewnolan.starwars.service;

import net.andrewnolan.starwars.exception.SwapiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@RestClientTest(SwapiClient.class)
@TestPropertySource(properties = "swapi.base-url=http://localhost")
class SwapiClientTest {

    /**
     * The MockRestServiceServer intercepts outbound HTTP calls made by SwapiClient.
     * We use it to set up expected requests and canned responses for each test.
     */
    @Autowired
    private MockRestServiceServer server;

    /**
     * The real SwapiClient instance, wired to the mock server by Spring.
     * This is the actual production code — not a mock.
     */
    @Autowired
    private SwapiClient swapiClient;

    // -------------------------------------------------------------------------
    // fetchList — URL construction
    // -------------------------------------------------------------------------

    /**
     * When no search or page parameters are provided, the URL should be
     * just /{resource}/ with no query string at all.
     */
    @Test
    void fetchList_callsCorrectUrl_withNoParams() {
        server.expect(requestTo("http://localhost/people/"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"count\":1,\"results\":[]}", MediaType.APPLICATION_JSON));

        String result = swapiClient.fetchList("people", null, null);

        assertThat(result).isEqualTo("{\"count\":1,\"results\":[]}");
        server.verify();
    }

    /**
     * When a search term is given, it should appear as ?search=... in the URL.
     * The term must be passed through exactly as-is (no modification).
     */
    @Test
    void fetchList_appendsSearchParam_whenProvided() {
        server.expect(requestTo("http://localhost/people/?search=Luke"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"count\":1,\"results\":[]}", MediaType.APPLICATION_JSON));

        String result = swapiClient.fetchList("people", "Luke", null);

        assertThat(result).contains("count");
        server.verify();
    }

    /**
     * When a page number is given, it should appear as ?page=... in the URL.
     * Pagination lets the browser load results in chunks rather than all at once.
     */
    @Test
    void fetchList_appendsPageParam_whenProvided() {
        server.expect(requestTo("http://localhost/films/?page=2"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"count\":6,\"results\":[]}", MediaType.APPLICATION_JSON));

        String result = swapiClient.fetchList("films", null, "2");

        assertThat(result).contains("count");
        server.verify();
    }

    /**
     * Both search and page can be provided at the same time.
     * The URL should include both as query parameters.
     */
    @Test
    void fetchList_appendsBothParams_whenProvided() {
        server.expect(requestTo("http://localhost/species/?search=human&page=3"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"count\":1,\"results\":[]}", MediaType.APPLICATION_JSON));

        String result = swapiClient.fetchList("species", "human", "3");

        assertThat(result).contains("count");
        server.verify();
    }

    // -------------------------------------------------------------------------
    // fetchList — request headers
    // -------------------------------------------------------------------------

    /**
     * Every request to swapi.dev must include the "Accept: application/json" header.
     * This tells the API that we want a JSON response (not XML or HTML).
     * This header is configured on the RestClient in the SwapiClient constructor.
     */
    @Test
    void fetchList_setsAcceptJsonHeader() {
        server.expect(requestTo("http://localhost/people/"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Accept", "application/json"))
                .andRespond(withSuccess("{\"count\":0,\"results\":[]}", MediaType.APPLICATION_JSON));

        swapiClient.fetchList("people", null, null);

        server.verify();
    }

    // -------------------------------------------------------------------------
    // fetchList — error handling
    // -------------------------------------------------------------------------

    /**
     * When swapi.dev returns a 404 with a "detail" field in the JSON body,
     * SwapiClient should throw a SwapiException with the same status (404)
     * and the message taken from that "detail" field.
     */
    @Test
    void fetchList_throwsSwapiException_onHttpError() {
        server.expect(requestTo("http://localhost/people/"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .body("{\"detail\":\"Not found\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> swapiClient.fetchList("people", null, null))
                .isInstanceOf(SwapiException.class)
                .satisfies(ex -> {
                    SwapiException swapiEx = (SwapiException) ex;
                    assertThat(swapiEx.getStatus()).isEqualTo(404);
                    assertThat(swapiEx.getMessage()).isEqualTo("Not found");
                });
    }

    /**
     * When swapi.dev returns an error response whose body is not valid JSON
     * (e.g. a raw HTML error page), SwapiClient should still throw a
     * SwapiException. Since it cannot parse the error message, it falls back
     * to a generic message and uses status 500.
     *
     * This exercises the "catch" block inside buildSwapiException().
     */
    @Test
    void fetchList_throwsSwapiException_with500_onUnparsableErrorBody() {
        server.expect(requestTo("http://localhost/people/"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("not-valid-json")
                        .contentType(MediaType.TEXT_PLAIN));

        assertThatThrownBy(() -> swapiClient.fetchList("people", null, null))
                .isInstanceOf(SwapiException.class)
                .satisfies(ex -> {
                    SwapiException swapiEx = (SwapiException) ex;
                    assertThat(swapiEx.getStatus()).isEqualTo(500);
                    assertThat(swapiEx.getMessage()).isEqualTo("SWAPI request failed");
                });
    }

    /**
     * When swapi.dev returns a 404 whose JSON body does NOT contain a "detail"
     * field, SwapiClient should fall back to the generic "SWAPI request failed"
     * message rather than returning null or crashing.
     *
     * This exercises the null-detail branch inside buildSwapiException().
     */
    @Test
    void fetchList_throwsSwapiException_withFallbackMessage_whenDetailFieldAbsent() {
        server.expect(requestTo("http://localhost/people/"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .body("{\"message\":\"something else\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> swapiClient.fetchList("people", null, null))
                .isInstanceOf(SwapiException.class)
                .satisfies(ex -> {
                    SwapiException swapiEx = (SwapiException) ex;
                    assertThat(swapiEx.getMessage()).isEqualTo("SWAPI request failed");
                });
    }

    // -------------------------------------------------------------------------
    // fetchById — URL construction and happy path
    // -------------------------------------------------------------------------

    /**
     * fetchById should call /{resource}/{id}/ and return whatever swapi.dev
     * sends back as a raw JSON string.
     */
    @Test
    void fetchById_callsCorrectUrl() {
        String responseBody = "{\"name\":\"Luke Skywalker\",\"height\":\"172\"}";
        server.expect(requestTo("http://localhost/people/1/"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(responseBody, MediaType.APPLICATION_JSON));

        String result = swapiClient.fetchById("people", "1");

        assertThat(result).isEqualTo(responseBody);
        server.verify();
    }

    // -------------------------------------------------------------------------
    // fetchById — error handling
    // -------------------------------------------------------------------------

    /**
     * A 404 from swapi.dev for a single-item request (e.g. ID does not exist)
     * should be converted to a SwapiException with status 404 and the message
     * from the "detail" field.
     */
    @Test
    void fetchById_throwsSwapiException_on404() {
        server.expect(requestTo("http://localhost/people/99999/"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .body("{\"detail\":\"Not found\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> swapiClient.fetchById("people", "99999"))
                .isInstanceOf(SwapiException.class)
                .satisfies(ex -> {
                    SwapiException swapiEx = (SwapiException) ex;
                    assertThat(swapiEx.getStatus()).isEqualTo(404);
                    assertThat(swapiEx.getMessage()).isEqualTo("Not found");
                });
    }

    /**
     * A 500 from swapi.dev with an empty body should produce a SwapiException
     * with status 500 and the generic fallback message.
     */
    @Test
    void fetchById_throwsSwapiException_on500() {
        server.expect(requestTo("http://localhost/films/1/"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> swapiClient.fetchById("films", "1"))
                .isInstanceOf(SwapiException.class)
                .satisfies(ex -> {
                    SwapiException swapiEx = (SwapiException) ex;
                    assertThat(swapiEx.getStatus()).isEqualTo(500);
                    assertThat(swapiEx.getMessage()).isEqualTo("SWAPI request failed");
                });
    }
}
