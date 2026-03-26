/**
 * StarWarsApplicationTest.java
 *
 * A "smoke test" for the entire Spring Boot application.
 *
 * What this test does:
 *   - Asks Spring to start the full application context — loading every bean,
 *     reading configuration, wiring all dependencies together — exactly as it
 *     does when the app runs for real.
 *   - If the context starts successfully, the test passes. If anything is broken
 *     (a missing bean, a bad configuration value, a circular dependency, etc.)
 *     the test fails with a descriptive error.
 *
 * Why this is useful:
 *   - It is the simplest possible safety net. If you rename a class, delete a
 *     bean, or introduce a wiring mistake, this test catches it immediately.
 *   - It runs in CI alongside the other tests, so broken app startup is caught
 *     before the code is deployed.
 *
 * Why @TestPropertySource is needed:
 *   - application.properties points swapi.base-url at the real swapi.dev URL.
 *   - We override it to http://localhost so the app starts cleanly without
 *     attempting any real network connections during the test.
 */
package net.andrewnolan.starwars;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * @SpringBootTest loads the full application context.
 * It is the highest-level Spring test annotation and the closest thing
 * to "run the real app" without actually starting a live server.
 *
 * @TestPropertySource(properties = ...) injects extra configuration values
 * for this test only. The assignment swapi.base-url=http://localhost
 * overrides the value from application.properties, preventing any real
 * HTTP calls to swapi.dev during startup.
 */
@SpringBootTest
@TestPropertySource(properties = "swapi.base-url=http://localhost")
class StarWarsApplicationTest {

    /**
     * An empty test body is intentional here.
     *
     * The test "passes" simply by reaching this point without throwing an
     * exception. All the meaningful work happens in @SpringBootTest's setup:
     * loading beans, reading config, wiring everything together.
     *
     * If the Spring context failed to start, JUnit would have reported a
     * failure before this method was even called.
     */
    @Test
    void contextLoads() {
        // No assertions needed — a successful context startup is the assertion.
    }
}
