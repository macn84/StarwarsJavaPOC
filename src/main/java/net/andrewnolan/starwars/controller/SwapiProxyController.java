/**
 * SwapiProxyController.java
 *
 * This file is the "front door" of the Java backend.
 *
 * When the React web page in the browser wants Star Wars data, it sends a
 * request to this server instead of going directly to the external Star Wars
 * API (swapi.dev). This server then fetches the data on the browser's behalf
 * and passes it back. That middleman pattern is called a "proxy".
 *
 * Why use a proxy at all?
 *   - It keeps the external API address hidden from the browser.
 *   - It gives us one place to add security checks, caching, or logging later.
 *   - It lets the frontend code always talk to the same address (/api/...)
 *     regardless of where the real data lives.
 *
 * Supported URL patterns:
 *   GET /api/people              → list all people (with optional ?search= and ?page=)
 *   GET /api/people/1            → get one person by their ID number
 *   GET /api/planets             → list all planets
 *   GET /api/planets/3           → get one planet by ID
 *   ... same pattern for films, starships, vehicles, species
 */
package net.andrewnolan.starwars.controller;

import net.andrewnolan.starwars.exception.SwapiException;
import net.andrewnolan.starwars.service.SwapiClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * @RestController tells Spring that every method in this class should send
 * its return value directly back to the browser as an HTTP response body
 * (rather than rendering an HTML template).
 *
 * @RequestMapping("/api") means every URL handled by this class will start
 * with "/api". So a method mapped to "/{resource}" is actually reachable
 * at "/api/{resource}".
 */
@RestController
@RequestMapping("/api")
public class SwapiProxyController {

    /**
     * This is a fixed list of the only resource names we allow.
     *
     * The Star Wars API has six data categories. We only forward requests
     * for these six names. If someone tries to request "/api/weapons" or
     * "/api/anything-else", we reject it immediately with an error rather
     * than forwarding a potentially bad request to the external API.
     *
     * Using a Set (rather than a List) makes the "does this name exist?"
     * check fast, even if the set were much larger.
     */
    private static final Set<String> VALID_RESOURCES = Set.of(
            "people", "planets", "films", "starships", "vehicles", "species"
    );

    /**
     * The SwapiClient is the helper that actually makes the HTTP calls to
     * swapi.dev. This controller does not talk to the external API directly;
     * it delegates that job to SwapiClient.
     *
     * Spring automatically creates a SwapiClient instance and injects it
     * here when the app starts — we never have to call "new SwapiClient()"
     * ourselves. This pattern is called "dependency injection".
     */
    private final SwapiClient swapiClient;

    /**
     * Constructor — Spring calls this automatically when it creates this controller.
     *
     * @param swapiClient The HTTP client for the Star Wars API, provided by Spring.
     */
    public SwapiProxyController(SwapiClient swapiClient) {
        this.swapiClient = swapiClient;
    }

    /**
     * Handles requests for a LIST of items in a category.
     *
     * Example requests this method answers:
     *   GET /api/people              → first page of all people
     *   GET /api/people?search=Luke  → search people whose name contains "Luke"
     *   GET /api/films?page=2        → second page of all films
     *
     * The method first checks that the resource name is one we support,
     * then asks SwapiClient to fetch the data, and finally wraps the
     * raw JSON string in an HTTP 200 OK response.
     *
     * @param resource The category name from the URL (e.g. "people", "planets").
     * @param search   Optional search term from the query string (?search=...).
     *                 Null when not provided.
     * @param page     Optional page number from the query string (?page=...).
     *                 Null when not provided — swapi.dev defaults to page 1.
     * @return An HTTP response containing the raw JSON from swapi.dev.
     */
    @GetMapping(value = "/{resource}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> list(
            @PathVariable String resource,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String page) {

        // Make sure the browser is asking for one of the six allowed categories.
        validateResource(resource);

        // Ask the SWAPI client to fetch the list from the external API.
        String body = swapiClient.fetchList(resource, search, page);

        // Send the JSON data back to the browser with a 200 OK status.
        return ResponseEntity.ok(body);
    }

    /**
     * Handles requests for a SINGLE item identified by its numeric ID.
     *
     * Example requests this method answers:
     *   GET /api/people/1    → Luke Skywalker's full data
     *   GET /api/planets/3   → Details for planet #3
     *   GET /api/films/4     → Details for film #4
     *
     * @param resource The category name (e.g. "people", "starships").
     * @param id       The unique number identifying the specific item (e.g. "1").
     * @return An HTTP response containing the raw JSON for that one item.
     */
    @GetMapping(value = "/{resource}/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> detail(
            @PathVariable String resource,
            @PathVariable String id) {

        // Make sure the browser is asking for one of the six allowed categories.
        validateResource(resource);

        // Ask the SWAPI client to fetch this specific item from the external API.
        String body = swapiClient.fetchById(resource, id);

        // Send the JSON data back to the browser with a 200 OK status.
        return ResponseEntity.ok(body);
    }

    /**
     * Checks that the requested resource name is one we support.
     *
     * If the name is not in our allowed list (VALID_RESOURCES), we throw a
     * SwapiException with HTTP status 400 (Bad Request). The GlobalExceptionHandler
     * will catch that exception and turn it into a JSON error message for the browser.
     *
     * This is a security measure — it prevents the app from accidentally
     * forwarding arbitrary paths to the external API.
     *
     * @param resource The resource name to check (e.g. "people", "dragons").
     * @throws SwapiException if the resource name is not in the allowed list.
     */
    private void validateResource(String resource) {
        if (!VALID_RESOURCES.contains(resource)) {
            throw new SwapiException(
                    "Unknown resource '" + resource + "'. Valid resources: " + VALID_RESOURCES,
                    400
            );
        }
    }
}
