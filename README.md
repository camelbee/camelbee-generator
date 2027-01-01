# CamelBee Generator

[![build](https://github.com/camelbee/camelbee-generator/actions/workflows/build.yml/badge.svg)](https://github.com/camelbee/camelbee-generator/actions/workflows/build.yml)

A small, self-hosted service that generates **production-ready Apache Camel microservices**
(Quarkus or Spring Boot) from the [CamelBee archetype](https://github.com/camelbee/camelbee-archetype).

It gives you three ways to generate the same project:

| Entry point | Where | Use it for |
|---|---|---|
| **Web UI** | `http://localhost:8090/` | Drag interfaces and backends onto a canvas, wire operations, download a ZIP |
| **REST API** | `POST http://localhost:8090/api/project/generate` | Scripts, CI, other tools |
| **MCP server** | `http://localhost:8090/mcp` | AI assistants (Claude Code, Cursor, OpenCode, ...) that generate and extend services for you |

No account, no API key, no limits beyond what your machine can handle. Licensed under Apache 2.0.

![The CamelBee Generator web UI: REST, MCP and AWS S3 interfaces wired through the Create and BatchCreate operations to LangChain4j agent, gRPC and AWS SQS backends](docs/images/generator-ui.png)

The generator is itself a CamelBee microservice: Quarkus + Apache Camel, with the REST API
defined contract-first in [`generator-api.yaml`](src/main/resources/openapi/generator-api.yaml).

---

## Quick Start

### Option A — Docker (no local Java or Maven needed)

```bash
docker run --rm -p 8090:8090 camelbee/camelbee-generator:5.0.0
```

Open <http://localhost:8090>. The image (linux/amd64 and linux/arm64) already contains the archetype
and every Maven plugin generation needs, so it works without access to a Maven repository.

Or with Docker Compose: `docker compose up` in this repository.

To build the image yourself, from GitHub `main` of the archetype or from a local checkout:

```bash
docker build -t camelbee-generator .
docker build --build-context archetype=../camelbee-archetype -t camelbee-generator .
```

Build arguments: `ARCHETYPE_REF` (git branch or tag to clone, default `main`) and
`ARCHETYPE_VERSION` (must match the archetype's `pom.xml` version, default `5.0.0`).

### Option B — Kubernetes

```bash
kubectl apply -f deploy/kubernetes/camelbee-generator.yaml
kubectl -n camelbee port-forward svc/camelbee-generator 8090:80
```

[`deploy/kubernetes/camelbee-generator.yaml`](deploy/kubernetes/camelbee-generator.yaml) creates a
`camelbee` namespace with a Deployment (non-root, probes, memory limit sized for two parallel
generations) and a ClusterIP Service, plus a commented Ingress. The generator has no
authentication, so add your own before exposing it outside the cluster.

### Option C — Run from source (Java 21 + Maven)

```bash
# 1. Install the archetype into your local Maven repository
git clone https://github.com/camelbee/camelbee-archetype.git
(cd camelbee-archetype && mvn install)

# 2. Build and run the generator (also builds the UI with a project-local Node)
git clone https://github.com/camelbee/camelbee-generator.git
cd camelbee-generator
mvn package
java -jar target/quarkus-app/quarkus-run.jar
```

For development, `mvn quarkus:dev -Dskip.ui=true` runs the backend with live reload, and
`cd src/main/webapp && npm install && npm run dev` serves the UI on <http://localhost:3000>
with `/api` proxied to port 8090.

---

## Using it

### Web UI

Open <http://localhost:8090>, add interfaces (how work enters the service) and backends (where
it goes), connect operations between them, and click **Generate Microservice**. The ZIP
downloads immediately. Recent designs are kept in your browser so you can reload and tweak them.

### REST API

```bash
curl -o order-service.zip \
  -H 'Content-Type: application/json' \
  -d '{
        "groupId": "com.example",
        "artifactId": "order-service",
        "framework": "QUARKUS",
        "interfaces": "REST,KAFKA",
        "interfacesDetails": "JSON,AVRO",
        "interfacesOperations": "LSO-CRO-GEO,CRO",
        "backends": "SQL,MOCK",
        "backendsDetails": "POSTGRESQL,MOCK",
        "backendsOperations": "LSO-CRO-GEO,CRO"
      }' \
  http://localhost:8090/api/project/generate
```

Each of `interfacesDetails` / `interfacesOperations` has one comma-separated entry per interface,
in the same order (likewise for backends). Use `-` to combine values inside one entry.
Operation codes: `CRO` create, `LSO` list, `GEO` get, `REO` replace, `UPO` update, `DEO` delete,
`CRB` batch create. See the [archetype README](https://github.com/camelbee/camelbee-archetype#archetype-parameters)
for every technology and option.

Errors come back as JSON with an HTTP status: `400` for an invalid request (with a message
saying what to fix), `503` when every generation slot is busy, `500` otherwise.

### MCP (AI assistants)

Register the server with your assistant, for example in Claude Code:

```bash
claude mcp add --transport http camelbee http://localhost:8090/mcp
```

or in a `.mcp.json`:

```json
{
  "mcpServers": {
    "camelbee": { "type": "http", "url": "http://localhost:8090/mcp" }
  }
}
```

The server exposes one tool, `generateMicroservice`, whose description teaches the assistant
every interface, backend, format and validation rule. Projects generated by CamelBee already ship
this setting for Claude Code, OpenCode, Codex and Cursor, so their `/cb-add-interface` and `/cb-add-backend` commands can call the
generator to fetch reference code for a new technology.

---

## Configuration

All settings are environment variables (or `application.yml` properties).

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8090` | HTTP port |
| `CAMELBEE_GENERATOR_DEFAULT_VERSION` | `5.0.0` | Archetype version used when a request doesn't set `camelbeeVersion` |
| `CAMELBEE_GENERATOR_SUPPORTED_VERSIONS` | `5.0.0` | Comma-separated versions callers may request; each must be resolvable by Maven |
| `CAMELBEE_GENERATOR_MAX_CONCURRENT` | `2` | Parallel generations. Each forks a Maven JVM (~800 MB peak) |
| `CAMELBEE_GENERATOR_ACQUIRE_TIMEOUT_SECONDS` | `60` | How long a request waits for a free slot before a `503` |
| `CAMELBEE_GENERATOR_TIMEOUT_MINUTES` | `10` | Hard limit for one Maven run |
| `CAMELBEE_GENERATOR_MAVEN_COMMAND` | `mvn` | Maven command, split on whitespace (e.g. `mvn -s /path/settings.xml`) |
| `CAMELBEE_GENERATOR_WORKSPACE_DIR` | `${java.io.tmpdir}/camelbee-generator` | Scratch space; each request's files are deleted when it finishes |
| `CAMELBEE_GENERATOR_CORS_ORIGINS` | `http://localhost:3000,http://localhost:8090` | Allowed browser origins |
| `MAVEN_OPTS` | — | Heap for the forked Maven build (the Docker image sets `-Xmx1024m`) |
| `LOG_LEVEL`, `LOG_JSON` | `INFO`, `false` | Logging |

> **Exposing it beyond localhost?** The generator has no authentication. Each request runs a
> Maven build, so put it behind your own auth / rate limiting (a reverse proxy is enough) before
> making it reachable from other machines.

---

## Project Structure

```
camelbee-generator/
├── Dockerfile, docker-compose.yml
├── deploy/kubernetes/                         # Deployment + Service manifest
├── .github/workflows/                         # build.yml (CI), release.yml (Docker Hub)
├── pom.xml                                    # Parent: io.camelbee:camelbee-quarkus-starter
└── src/
    ├── main/java/io/camelbee/generator/
    │   ├── routes/consumer/rest/              # REST entry point (bound to the OpenAPI spec)
    │   ├── routes/consumer/mcp/               # MCP tool + validation
    │   ├── routes/central/                    # Shared generation route
    │   ├── processor/ArchetypeGeneratorProcessor.java   # Builds and runs mvn archetype:generate, zips the result
    │   └── exception/                         # Error mapping (REST JSON / MCP tool errors)
    ├── main/resources/
    │   ├── application.yml
    │   └── openapi/generator-api.yaml
    ├── main/webapp/                           # React + MUI UI (Vite), copied to the app root at build time
    └── test/java/                             # Unit tests
```

## Tests

| Level | Where | What it covers | Run |
|---|---|---|---|
| Unit | `src/test` | Validation, Maven command building, error mapping, MCP parameter checks | `mvn test` |
| UI unit | `src/main/webapp` | React components and data (vitest) | `mvn test` or `npm test` there |
| Integration | `src/integration-test` | The running app over REST and MCP, with **real** generations from the archetype in your local Maven repository | `mvn verify` |
| Black-box | `src/black-box-test` | The **Docker image** from the outside (Testcontainers): UI, both frameworks, MCP, invalid input, parallel requests | `mvn verify -Pblack-box-test` |
| Browser | `src/main/webapp/e2e` | Playwright flows in a real browser | see below |

```bash
mvn test -Dskip.ui=true                       # backend unit tests only
mvn verify                                    # + UI + integration (needs camelbee-archetype installed: mvn install there)

docker build --build-context archetype=../camelbee-archetype -t camelbee-generator:local .
mvn verify -Pblack-box-test -Dskip.ui=true    # black-box against camelbee-generator:local
#   -Dbbtest.image=camelbee/camelbee-generator:5.0.0   test another image
#   -Dbbtest.url=http://localhost:8090                 test an already running generator

cd src/main/webapp/e2e && npm install && npm run setup && npm test   # Playwright
```

---

## Related Projects

- [camelbee](https://github.com/camelbee/camelbee) — core library, starters and the debugger UI
- [camelbee-archetype](https://github.com/camelbee/camelbee-archetype) — the Maven archetype this service runs
- [camelbee-examples](https://github.com/camelbee/camelbee-examples) — example microservices

## License

Copyright 2023 Rahmi Ege Karaosmanoglu — [Apache License 2.0](LICENSE)
