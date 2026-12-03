# CamelBee Generator — Development Guide

Guide for working ON the generator. For what it does and how to run it, see [README.md](README.md).

## What it is

A Quarkus + Apache Camel service (itself built on `io.camelbee:camelbee-quarkus-starter`) that runs
`mvn archetype:generate` against [camelbee-archetype](https://github.com/camelbee/camelbee-archetype)
and returns the project as a ZIP. Three entry points share one generation route:

```
Web UI (src/main/webapp) ─┐
REST  POST /api/project/generate ─┼─> direct:centralGenerateProject ─> ArchetypeGeneratorProcessor ─> mvn archetype:generate ─> ZIP
MCP   /mcp  generateMicroservice ─┘
```

## Key files

| File | Role |
|---|---|
| `src/main/resources/openapi/generator-api.yaml` | REST contract. `servers[0].url` path (`/api`) is the base path; `operationId` → `direct:` route. Models are generated into `io.camelbee.generator.model.api.json` |
| `routes/consumer/rest/RestConsumerRoute.java` | `rest().openApi()` binding + `direct:generateProject` |
| `routes/consumer/mcp/McpTools.java` | MCP tool. Its description is the assistant's only documentation — keep it accurate when the archetype gains technologies. `validateParameters` mirrors the UI's validation |
| `routes/central/CentralGenerateProjectRoute.java` | Shared route |
| `processor/ArchetypeGeneratorProcessor.java` | Input validation, command construction (`buildCommand`, unit-tested without Maven), concurrency slots, process execution, zipping, cleanup |
| `exception/ErrorMetaResolver.java` | Exception → status/code. Only `IllegalArgumentException` messages reach clients verbatim — keep them user-facing and free of internals |
| `src/main/webapp/src/data.js` | UI catalogue of interfaces/backends/formats/operations and `CAMELBEE_VERSIONS` |

## Rules

- **Every value that reaches Maven or the filesystem is validated** in `buildCommand` (`groupId`, `artifactId`, `version`, `packageName`, `serviceName` against strict patterns; versions against the configured list). The command is run via `ProcessBuilder` with one argument per element — never through a shell. Keep it that way.
- **New archetype technology or option?** Update, in the same change: `McpTools` description + `validateParameters`, `data.js` in the UI, and the version maps in `ArchetypeGeneratorProcessor` (`MIN_VERSION_BY_TECH`) if it only exists from a given archetype version.
- **New archetype version?** Bump `default-version`/`supported-versions` in `application.yml`, `ARCHETYPE_VERSION` in the `Dockerfile`, and `CAMELBEE_VERSIONS` in `data.js`.
- CamelBee route conventions apply: `camelBeeRouteConfigurer.configureRoute(this)` first in every route; consumer routes use `genericExceptionHandler.appErrorHandler()`, the central route `noErrorHandler()`.

## Commands

```bash
mvn test                       # backend + UI unit tests
mvn test -Dskip.ui=true        # backend only
mvn verify -Dskip.ui=true      # + integration tests (real generations; archetype must be installed)
mvn verify -Pblack-box-test -Dskip.ui=true -Dbbtest.image=camelbee-generator:local   # Docker image
mvn package                    # full build (UI is built with a project-local Node)
java -jar target/quarkus-app/quarkus-run.jar
mvn quarkus:dev -Dskip.ui=true # backend live reload; UI: cd src/main/webapp && npm run dev
```

Running generations locally needs the archetype installed in `~/.m2` (`mvn install` in camelbee-archetype).

Tests: `src/test` (unit), `src/integration-test` (`*IntegrationTest`, real generations over REST and
MCP), `src/black-box-test` (`*BlackBoxTest`, the Docker image via Testcontainers). Request bodies and
assertions on the generated ZIP are shared in `src/test/java/.../testsupport/`, so integration and
black-box tests check the same contract; extend them there when the archetype gains a technology.

## Releasing

The generator version equals the archetype version it ships (4.2.0 → archetype 4.2.0).

1. camelbee `X.Y.Z` is on Maven Central (the generator's parent is `camelbee-quarkus-starter:X.Y.Z`).
2. camelbee-archetype is tagged `vX.Y.Z` (the image is built from that tag).
3. Here: `pom.xml` version, `ARCHETYPE_VERSION` in the `Dockerfile`, image tag in `docker-compose.yml` and `deploy/kubernetes/`, README, `CAMELBEE_VERSIONS` in `data.js`; then `git tag vX.Y.Z && git push origin vX.Y.Z`.
4. `.github/workflows/release.yml` tests, smoke-tests the image and pushes `camelbee/camelbee-generator:X.Y.Z`, `X.Y` and `latest` (amd64 + arm64). Needs repository secrets `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN`.
