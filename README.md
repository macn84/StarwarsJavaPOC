# Star Wars Browser — Java/Spring Boot POC

A Java proof-of-concept replicating the [Node.js Star Wars browser](../Starwars/), built with Spring Boot. It proxies the [SWAPI](https://swapi.dev/) API and serves the React frontend as static assets.

## Stack

- **Backend**: Java 21 + Spring Boot 3.4 (embedded Tomcat)
- **Frontend**: React 18 + Vite (pre-built, served as static files)
- **Build tool**: Maven

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.9+

### Run

```bash
mvn spring-boot:run
```

App is available at `http://localhost:8080`.

### Build

```bash
mvn package
java -jar target/starwars-0.0.1-SNAPSHOT.jar
```

### Test

```bash
mvn test
```

## API Endpoints

All endpoints are prefixed with `/api`.

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/{resource}` | List items (supports `?search=` and `?page=`) |
| GET | `/api/{resource}/{id}` | Get a single item by ID |

Valid resources: `people`, `planets`, `films`, `starships`, `vehicles`, `species`

## Project Structure

```
src/
  main/
    java/net/andrewnolan/starwars/
      StarWarsApplication.java          # Entry point
      controller/SwapiProxyController.java  # REST endpoints
      service/SwapiClient.java          # HTTP client for swapi.dev
      exception/                        # Error handling
    resources/
      application.properties            # Config (port, SWAPI base URL)
      static/                           # Pre-built React frontend
  test/
    java/net/andrewnolan/starwars/      # Unit tests
```

## Configuration

Edit `src/main/resources/application.properties`:

```properties
server.port=8080
swapi.base-url=https://swapi.dev/api
```
