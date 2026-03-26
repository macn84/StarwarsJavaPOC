/**
 * SwapiProxyControllerTest.java
 *
 * Tests for SwapiProxyController — the class that receives HTTP requests from
 * the browser and routes them to the SwapiClient service.
 *
 * What we are testing here:
 *   - The controller accepts GET requests at the right URLs.
 *   - It passes the correct arguments (resource, search, page, id) to SwapiClient.
 *   - It returns the body from SwapiClient unchanged with HTTP 200.
 *   - It rejects unknown resource names with HTTP 400.
 *   - It sets Content-Type: application/json on every response.
 *
 * How the test setup works:
 *   - @WebMvcTest(SwapiProxyController.class) starts a stripped-down Spring
 *     context that includes only the web layer (controller + filters + exception
 *     handlers). No real HTTP server, no database, no SwapiClient bean.
 *   - @MockBean SwapiClient replaces SwapiClient with a Mockito mock. We tell
 *     the mock what to return for specific inputs using when(...).thenReturn(...).
 *   - MockMvc lets us send fake HTTP requests and inspect the responses,
 *     all in memory without touching the network.
 *
 * Note: GlobalExceptionHandler (@RestControllerAdvice) is automatically
 * included by @WebMvcTest, so error-response behaviour is tested here too.
 */
package net.andrewnolan.starwars.controller;

import net.andrewnolan.starwars.service.SwapiClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SwapiProxyController.class)
class SwapiProxyControllerTest {

    /**
     * MockMvc lets us fire fake HTTP requests at the controller and
     * inspect the resulting response — status code, headers, body — all
     * without starting a real web server.
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * A Mockito mock of SwapiClient. The controller will call this mock instead
     * of the real SwapiClient. We control exactly what it returns in each test.
     */
    @MockitoBean
    private SwapiClient swapiClient;

    // =========================================================================
    // list endpoint — happy path
    // =========================================================================

    /**
     * Basic happy path: a valid resource with no query parameters should return
     * HTTP 200 and pass the SwapiClient response body directly back to the browser.
     */
    @Test
    void list_returns200_withBodyFromClient_forValidResource() throws Exception {
        when(swapiClient.fetchList("people", null, null))
                .thenReturn("{\"count\":82,\"results\":[]}");

        mockMvc.perform(get("/api/people"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"count\":82,\"results\":[]}"));
    }

    /**
     * When the browser sends ?search=Luke, the controller must forward that
     * search term to SwapiClient as the second argument.
     * We use Mockito's verify() to confirm the correct args were passed.
     */
    @Test
    void list_passesSearchParam_toClient() throws Exception {
        when(swapiClient.fetchList("people", "Luke", null))
                .thenReturn("{\"count\":1,\"results\":[]}");

        mockMvc.perform(get("/api/people?search=Luke"))
                .andExpect(status().isOk());

        verify(swapiClient).fetchList("people", "Luke", null);
    }

    /**
     * When the browser sends ?page=2, the controller must forward the page
     * number to SwapiClient as the third argument.
     */
    @Test
    void list_passesPageParam_toClient() throws Exception {
        when(swapiClient.fetchList("films", null, "2"))
                .thenReturn("{\"count\":6,\"results\":[]}");

        mockMvc.perform(get("/api/films?page=2"))
                .andExpect(status().isOk());

        verify(swapiClient).fetchList("films", null, "2");
    }

    /**
     * Both search and page can arrive together in the same request.
     * Both must be forwarded to SwapiClient.
     */
    @Test
    void list_passesBothSearchAndPage_toClient() throws Exception {
        when(swapiClient.fetchList("species", "human", "3"))
                .thenReturn("{\"count\":1,\"results\":[]}");

        mockMvc.perform(get("/api/species?search=human&page=3"))
                .andExpect(status().isOk());

        verify(swapiClient).fetchList("species", "human", "3");
    }

    /**
     * Every one of the six allowed resource categories must return HTTP 200.
     *
     * @ParameterizedTest runs this test once per value in @ValueSource,
     * so we get six separate test runs without writing six identical methods.
     */
    @ParameterizedTest
    @ValueSource(strings = {"people", "planets", "films", "starships", "vehicles", "species"})
    void list_acceptsAllSixValidResources(String resource) throws Exception {
        when(swapiClient.fetchList(eq(resource), isNull(), isNull()))
                .thenReturn("{\"count\":1,\"results\":[]}");

        mockMvc.perform(get("/api/" + resource))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // list endpoint — validation
    // =========================================================================

    /**
     * If the browser asks for a resource that is not in the allowed list
     * (e.g. "dragons"), the controller must return HTTP 400 Bad Request.
     * SwapiClient should never be called for an invalid resource.
     */
    @Test
    void list_returns400_forUnknownResource() throws Exception {
        mockMvc.perform(get("/api/dragons"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(swapiClient);
    }

    // =========================================================================
    // list endpoint — response headers
    // =========================================================================

    /**
     * The response must declare Content-Type: application/json so the browser
     * knows how to interpret the body.
     */
    @Test
    void list_responseContentType_isApplicationJson() throws Exception {
        when(swapiClient.fetchList("people", null, null))
                .thenReturn("{\"count\":0,\"results\":[]}");

        mockMvc.perform(get("/api/people"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // =========================================================================
    // detail endpoint — happy path
    // =========================================================================

    /**
     * Basic happy path for the detail endpoint: a valid resource + numeric ID
     * should return HTTP 200 and the body from SwapiClient.
     */
    @Test
    void detail_returns200_withBodyFromClient() throws Exception {
        when(swapiClient.fetchById("people", "1"))
                .thenReturn("{\"name\":\"Luke Skywalker\"}");

        mockMvc.perform(get("/api/people/1"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"name\":\"Luke Skywalker\"}"));
    }

    /**
     * The resource name and numeric ID from the URL must both be forwarded
     * to SwapiClient unchanged.
     */
    @Test
    void detail_passesResourceAndId_toClient() throws Exception {
        when(swapiClient.fetchById("starships", "9"))
                .thenReturn("{\"name\":\"Death Star\"}");

        mockMvc.perform(get("/api/starships/9"))
                .andExpect(status().isOk());

        verify(swapiClient).fetchById("starships", "9");
    }

    /**
     * All six valid resource categories must work with the detail endpoint.
     */
    @ParameterizedTest
    @ValueSource(strings = {"people", "planets", "films", "starships", "vehicles", "species"})
    void detail_acceptsAllSixValidResources(String resource) throws Exception {
        when(swapiClient.fetchById(eq(resource), eq("1")))
                .thenReturn("{\"name\":\"test\"}");

        mockMvc.perform(get("/api/" + resource + "/1"))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // detail endpoint — validation
    // =========================================================================

    /**
     * An unknown resource on the detail endpoint must also return HTTP 400.
     * SwapiClient must not be called.
     */
    @Test
    void detail_returns400_forUnknownResource() throws Exception {
        mockMvc.perform(get("/api/weapons/1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(swapiClient);
    }

    // =========================================================================
    // detail endpoint — response headers
    // =========================================================================

    /**
     * The detail endpoint must also set Content-Type: application/json.
     */
    @Test
    void detail_responseContentType_isApplicationJson() throws Exception {
        when(swapiClient.fetchById("people", "1"))
                .thenReturn("{\"name\":\"Luke Skywalker\"}");

        mockMvc.perform(get("/api/people/1"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }
}
