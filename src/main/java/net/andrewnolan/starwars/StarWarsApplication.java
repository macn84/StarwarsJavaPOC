/**
 * StarWarsApplication.java
 *
 * This is the starting point of the entire Star Wars Browser application.
 * When you run this file, it boots up the web server so that people can
 * open a browser and use the app.
 *
 * Think of this file as the "on switch" for the application. It does not
 * contain any business logic — its only job is to get everything up and
 * running.
 *
 * Under the hood, it uses a framework called Spring Boot, which handles
 * all the boring setup work (like starting a web server, wiring components
 * together, etc.) so that we only have to write a few lines of code here.
 */
package net.andrewnolan.starwars;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The @SpringBootApplication annotation tells Spring Boot:
 *   1. This is a Spring application — please set it up automatically.
 *   2. Scan this package and all sub-packages for components to load.
 *   3. Apply all default Spring Boot configuration.
 *
 * Without this annotation the app would not start.
 */
@SpringBootApplication
public class StarWarsApplication {

    /**
     * The main() method is the very first thing Java runs when you launch
     * the application from the command line (e.g. "java -jar starwars.jar").
     *
     * SpringApplication.run() hands control over to Spring Boot, which then:
     *   - Starts an embedded web server (Tomcat) on port 8080.
     *   - Loads all the controllers, services, and other components.
     *   - Makes the app ready to accept browser requests.
     *
     * @param args Any command-line arguments passed when starting the app.
     *             We do not use any here, but Spring Boot accepts some
     *             (e.g. --server.port=9090 to override the port).
     */
    public static void main(String[] args) {
        SpringApplication.run(StarWarsApplication.class, args);
    }
}
