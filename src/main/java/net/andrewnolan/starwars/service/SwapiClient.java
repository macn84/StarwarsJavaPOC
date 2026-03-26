/**
 * SwapiClient.java
 *
 * This file is responsible for actually talking to the external Star Wars API
 * at https://swapi.dev/api.
 *
 * Think of it as a specialised telephone operator: when the controller asks
 * "fetch me a list of planets", SwapiClient dials up swapi.dev, waits for
 * the response, and hands the raw JSON text back. If swapi.dev picks up and
 * says something went wrong, SwapiClient translates that into a SwapiException
 * so the rest of the application can handle it cleanly.
 *
 * Key responsibilities:
 *   1. Build the correct URL to call on swapi.dev.
 *   2. Send the HTTP GET request.
 *   3. Return the response body as a plain String of JSON text.
 *   4. If swapi.dev returns an error, extract the error message and
 *      throw a SwapiException with the right HTTP status code.
 */
package net.andrewnolan.starwars.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.andrewnolan.starwars.exception.SwapiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;


/**
 * @Service tells Spring that this class is a "service" — a component that
 * contains business/integration logic. Spring will create exactly one instance
 * of this class when the app starts and make it available wherever it is needed
 * (in this case, the SwapiProxyController uses it).
 */
@Service
public class SwapiClient {

    /**
     * RestClient is Spring's modern HTTP client for making outbound web requests.
     * We build it once in the constructor (with the base URL pre-configured) and
     * then reuse it for every call. Building it once is more efficient than
     * creating a new client on every request.
     */
    private final RestClient restClient;

    /**
     * ObjectMapper is a Jackson library tool that can read and write JSON.
     * We only need it here to parse error responses from swapi.dev so we
     * can extract a human-readable error message.
     *
     * One instance is sufficient for the lifetime of the application.
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Constructor — Spring calls this when it creates this service.
     *
     * The @Value("${swapi.base-url}") annotation tells Spring to read the
     * value of the "swapi.base-url" property from application.properties and
     * inject it as the baseUrl parameter. That way the URL is configurable
     * without changing code.
     *
     * We accept a RestClient.Builder rather than calling RestClient.builder()
     * ourselves. Spring Boot auto-configures and provides this builder bean.
     * In tests, the @RestClientTest slice replaces this builder with one that
     * is wired to a MockRestServiceServer, allowing tests to intercept and
     * verify HTTP calls without making real network requests.
     *
     * The RestClient is built here with:
     *   - baseUrl: the root address of swapi.dev (everything else is a path on top).
     *   - defaultHeader "Accept: application/json": tells swapi.dev we want JSON back.
     *
     * @param builder The RestClient.Builder provided by Spring (real in production,
     *                mock-wired in tests).
     * @param baseUrl The root URL of the Star Wars API, e.g. "https://swapi.dev/api".
     */
    public SwapiClient(RestClient.Builder builder,
                       @Value("${swapi.base-url}") String baseUrl) {
        this.restClient = builder
                .baseUrl(baseUrl)
                .defaultHeader("Accept", "application/json")
                .build();
    }

    /**
     * Fetches a list of items from a given category on swapi.dev.
     *
     * Examples of what this builds and calls:
     *   fetchList("people", null,   null) → GET https://swapi.dev/api/people/
     *   fetchList("people", "Luke", null) → GET https://swapi.dev/api/people/?search=Luke
     *   fetchList("films",  null,   "2" ) → GET https://swapi.dev/api/films/?page=2
     *
     * The "IfPresent" helpers mean: only add the query parameter to the URL
     * if the value is not null. So passing null for search does NOT add
     * "?search=" to the URL — it simply omits that parameter entirely.
     *
     * @param resource The category to fetch (e.g. "people", "planets").
     * @param search   Optional text to filter results by name/title. Can be null.
     * @param page     Optional page number for pagination. Can be null (defaults to 1).
     * @return The raw JSON response body as a String.
     * @throws SwapiException if swapi.dev returns an error response.
     */
    public String fetchList(String resource, String search, String page) {
        // Build the path and attach any search/page query parameters that were provided.
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath("/{resource}/")
                .queryParamIfPresent("search", java.util.Optional.ofNullable(search))
                .queryParamIfPresent("page", java.util.Optional.ofNullable(page));

        return restClient.get()
                // Fill in the {resource} placeholder and convert to a URL string.
                .uri(uri.buildAndExpand(resource).toUriString())
                .retrieve()
                // If swapi.dev replies with any error status (4xx or 5xx),
                // convert the response into a SwapiException and throw it.
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    throw buildSwapiException(resp);
                })
                // Read the entire response body as a plain String and return it.
                .body(String.class);
    }

    /**
     * Fetches a single item from a given category by its unique ID.
     *
     * Examples:
     *   fetchById("people", "1") → GET https://swapi.dev/api/people/1/
     *   fetchById("films",  "4") → GET https://swapi.dev/api/films/4/
     *
     * @param resource The category (e.g. "starships", "species").
     * @param id       The numeric ID of the specific item (e.g. "1", "42").
     * @return The raw JSON response body for that single item as a String.
     * @throws SwapiException if swapi.dev returns an error response.
     */
    public String fetchById(String resource, String id) {
        return restClient.get()
                // Spring fills in both {resource} and {id} from the extra arguments.
                .uri("/{resource}/{id}/", resource, id)
                .retrieve()
                // Same error handling as fetchList — any HTTP error becomes a SwapiException.
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    throw buildSwapiException(resp);
                })
                .body(String.class);
    }

    /**
     * Converts a bad HTTP response from swapi.dev into a SwapiException.
     *
     * When swapi.dev returns an error (e.g. 404 Not Found, 500 Server Error),
     * we do not just crash. Instead, this method:
     *   1. Reads the HTTP status code from the response (e.g. 404).
     *   2. Reads the response body and tries to find a "detail" field in the JSON
     *      which usually contains a human-readable error message.
     *   3. Builds a SwapiException with that status code and message.
     *
     * If anything goes wrong while reading the error response itself (e.g. the
     * body is empty or not valid JSON), we fall back to a generic 500 error
     * message so the caller always gets a clean exception rather than a crash.
     *
     * @param resp The HTTP response object that contains the error status and body.
     * @return A SwapiException carrying the error status code and message.
     */
    private SwapiException buildSwapiException(
            org.springframework.http.client.ClientHttpResponse resp) {
        int status;
        String message;
        try {
            // Read the numeric HTTP status code from the response (e.g. 404, 500).
            status = resp.getStatusCode().value();

            // Read all bytes of the response body (the error message payload).
            byte[] body = resp.getBody().readAllBytes();

            // Parse the bytes as JSON so we can look up individual fields.
            JsonNode node = objectMapper.readTree(body);

            // swapi.dev typically puts its error text in a field called "detail".
            JsonNode detail = node.get("detail");

            // Use the "detail" message if it exists; otherwise use a fallback string.
            message = (detail != null && !detail.isNull())
                    ? detail.asText()
                    : "SWAPI request failed";
        } catch (Exception e) {
            // If we could not even parse the error response, use safe defaults.
            status = 500;
            message = "SWAPI request failed";
        }
        return new SwapiException(message, status);
    }
}
