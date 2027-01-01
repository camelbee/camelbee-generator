package io.camelbee.generator.routes.consumer.mcp;

import io.camelbee.generator.model.api.json.ProjectRequest;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import io.quarkiverse.mcp.server.ToolCallException;
import io.smallrye.common.annotation.Blocking;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.FluentProducerTemplate;
import tools.jackson.databind.ObjectMapper;

/**
 * MCP (Model Context Protocol) Tools for CamelBee microservice generation.
 *
 * <p>Exposes the microservice generation capability as an MCP tool that AI assistants
 * (Claude Code, Cursor, etc.) can call to generate Apache Camel microservices.</p>
 *
 * @author camelbee
 */
@Singleton
@Blocking
@Slf4j
public class McpTools {

  @Inject
  FluentProducerTemplate fluentProducerTemplate;

  @Inject
  ObjectMapper objectMapper;

  @Tool(description = "Generate a production-ready Apache Camel microservice with the specified "
      + "interfaces, backends, and configuration. "
      + "RESPONSE FORMAT: Returns a JSON string with fields: "
      + "filename (string, e.g. 'my-service-uuid.zip'), "
      + "size (integer, ZIP size in bytes), "
      + "framework (string, 'QUARKUS' or 'SPRINGBOOT'), "
      + "interfaces (string, what was requested), "
      + "backends (string, what was requested), "
      + "zipBase64 (string, the complete Maven project as a base64-encoded ZIP file). "
      + "To save the project: decode the zipBase64 field from base64 to binary and write it as a .zip file. "
      + "AFTER SAVING THE ZIP — do all of this, in order: (1) unzip it into a NEW folder named after the "
      + "artifactId; (2) delete the zip; (3) STOP. Do not begin adapting the project to the user's domain from "
      + "the session that called this tool. The generated project ships AI-assistant context files — CLAUDE.md "
      + "and .claude/ for Claude Code, AGENTS.md for Cursor, Codex and OpenCode, "
      + ".github/copilot-instructions.md for Copilot — plus slash commands (/cb-add-interface, /cb-add-backend, "
      + "/cb-add-operation, /cb-replace-domain, /cb-run-tests, /cb-debug). Those rules and commands only load "
      + "when a session is rooted INSIDE the project folder. Tell the user to open a fresh session there and "
      + "continue from it. Building their domain from the current session means working without the "
      + "architecture, Camel DSL and test patterns the scaffold exists to supply — which is the one mistake "
      + "that wastes the value of generating it. "
      + "The ZIP contains the complete Maven project with routes, models, mappers, "
      + "unit/integration/black-box tests, Docker support, and CI/CD configuration. "
      + "IMPORTANT: Each interface and backend must have a matching details and operations entry "
      + "(comma-separated, same order, same count). "
      + "Use '-' to separate multiple values within one entry (e.g. 'JSON-XML' or 'CRO-LSO-GEO'). "
      + "CONCEPT: 'interfaces' are INBOUND channels — how work ENTERS the service. 'backends' are OUTBOUND channels — how the service sends work out. "
      + "API interfaces (REST/SOAP/GRAPHQL/GRPC/MCP/WEBSOCKET) EXPOSE a synchronous endpoint that clients call. "
      + "Messaging interfaces (JMS/AMQP/KAFKA/MQTT/RABBITMQ) SUBSCRIBE/CONSUME from a queue or topic — each incoming message triggers a route (service is a "
      + "consumer, not a broker). "
      + "FILE interface POLLS an input directory; each new file triggers a route. "
      + "FTP/SFTP interfaces POLL a remote directory over FTP/SFTP; each new remote file triggers a route. "
      + "Database interfaces (SQL/JPA/CASSANDRA/MONGODB) POLL a table or collection on an interval (configured via poll.period); new rows/documents trigger a"
      + " route. "
      + "AWS interfaces (AWSSQS/AWSDYNAMODB/AWSS3) POLL the AWS resource. "
      + "So interfaces='KAFKA' means the service SUBSCRIBES to a Kafka topic (it does NOT expose a Kafka endpoint). "
      + "interfaces='SQL' means the service POLLS a DB table (it does NOT expose SQL). "
      + "NATIVE BUILD CAVEAT: when framework='QUARKUS' and CACHE backend uses detail='REDIS' or 'VALKEY', "
      + "the generated project cannot be compiled to a Quarkus native image (JVM mode works). "
      + "For native-compatible caching pick 'INFINISPAN' or 'CAFFEINE'. "
      + "OPERATION CONSTRAINTS (enforced server-side — these components do NOT accept the full 7-op set): "
      + "LANGCHAIN4JAGENT backend: 'CRO' only — an agent call is a stateless request/response. "
      + "CACHE backend: CRO-CRB-REO-UPO-DEO — write-through only, no LSO/GEO. "
      + "FILE, FTP and SFTP backends: CRO-REO-UPO-DEO — no CRB, there is no native batch write. "
      + "FTP and SFTP interfaces: CRO-CRB-REO-UPO-DEO — no LSO/GEO, there are no query semantics. "
      + "LANGCHAIN4JEMBEDDING backend: the full LSO-CRO-CRB-GEO-REO-UPO-DEO set (built from ADD/SEARCH/REMOVE). "
      + "VALIDATION RULES (enforced server-side — violating any of these returns an error immediately): "
      + "(1) At least one interface AND at least one backend are required. "
      + "(2) Counts must match within each group: interfaces, interfacesDetails, and interfacesOperations "
      + "must all have the same number of comma-separated entries; "
      + "backends, backendsDetails, and backendsOperations must all have the same number of comma-separated entries. "
      + "(3) Every interface must have at least one operation — no empty entry in interfacesOperations. "
      + "(4) Every backend must have at least one operation — no empty entry in backendsOperations. "
      + "(5) Every operation code that appears in any interface's operations must be handled by at least one backend: "
      + "the union of all operation codes across interfacesOperations must equal the union across backendsOperations. "
      + "Example: if interfaces use 'CRO-LSO-GEO' you cannot have a backend with only 'CRO-LSO' — "
      + "GEO would be unconnected. Either add GEO to a backend or remove it from the interface. "
      + "(6) Every operation code that appears in any backend's operations must be provided by at least one interface: "
      + "no backend can handle an operation code that no interface exposes. "
      + "In practice rules (5) and (6) mean: the SET of distinct operation codes across all interfaces "
      + "must exactly equal the SET of distinct operation codes across all backends. "
      + "SIMPLE EXAMPLE: interfaces='REST', interfacesDetails='JSON', interfacesOperations='CRO-LSO-GEO', "
      + "backends='MOCK', backendsDetails='MOCK', backendsOperations='CRO-LSO-GEO'. "
      + "FULL EXAMPLE: interfaces='REST,KAFKA,SQL', interfacesDetails='OAUTH_K-JSON-XML,AVRO,POSTGRESQL-JSON', "
      + "interfacesOperations='LSO-CRO-GEO-REO-UPO-DEO,CRO-UPO,CRO-DEO', "
      + "backends='REST,KAFKA,SQL', backendsDetails='JSON,PROTO,POSTGRESQL', "
      + "backendsOperations='LSO-CRO-GEO,CRO-UPO,CRO-DEO'. "
      + "CACHE EXAMPLE (Quarkus native-safe — uses CAFFEINE; pick INFINISPAN for distributed native): "
      + "interfaces='REST', interfacesDetails='JSON', interfacesOperations='CRO-UPO-DEO', "
      + "backends='CACHE,SQL', backendsDetails='CAFFEINE,POSTGRESQL', "
      + "backendsOperations='CRO-UPO-DEO,CRO-UPO-DEO'. "
      + "PRODUCTION-LIKE EXAMPLE (2 interfaces, 4 backends — mismatched counts are fine, each list is independent): "
      + "interfaces='REST,KAFKA', interfacesDetails='OAUTH_K-JSON,AVRO', "
      + "interfacesOperations='LSO-CRO-GEO-UPO-DEO,CRO-UPO', "
      + "backends='MONGODB,CACHE,KAFKA,MOCK', backendsDetails='MONGODB,CAFFEINE,AVRO,MOCK', "
      + "backendsOperations='LSO-CRO-GEO-UPO-DEO,CRO-UPO-DEO,CRO-UPO,CRO-UPO-DEO'. "
      + "WEBSOCKET EXAMPLE (WEBSOCKET takes exactly one format — radio, not checkbox): "
      + "interfaces='WEBSOCKET', interfacesDetails='JSON', interfacesOperations='LSO-CRO-GEO-UPO-DEO', "
      + "backends='MOCK', backendsDetails='MOCK', backendsOperations='LSO-CRO-GEO-UPO-DEO'. "
      + "FILE WITH CSV EXAMPLE (FILE and AWSS3 also accept CSV formats: CSVJ, CSVX, CSVP, CSVA): "
      + "interfaces='FILE', interfacesDetails='JSON-CSVJ-CSVX', interfacesOperations='CRO-UPO-DEO', "
      + "backends='FILE,MOCK', backendsDetails='JSON,MOCK', backendsOperations='CRO-UPO-DEO,CRO-UPO-DEO'. "
      + "COMPLETE EXAMPLE with all 21 interfaces and all 23 backends: "
      + "interfaces='REST,SOAP,FILE,FTP,SFTP,JMS,SQL,JPA,AMQP,KAFKA,GRAPHQL,MCP,WEBSOCKET,GRPC,MQTT,RABBITMQ,AWSSQS,CASSANDRA,MONGODB,AWSDYNAMODB,"
      + "AWSS3', "
      + "interfacesDetails='OAUTH_K-JSON-XML,SOAP,JSON-XML,JSON-XML,JSON-XML,JSON,POSTGRESQL-JSON,POSTGRESQL-JSON,JSON,AVRO,OAUTH_K-GRAPHQL,"
      + "OAUTH_K-MCP,XML,GRPC,JSON,JSON,JSON,JSON,JSON,JSON,JSON', "
      + "interfacesOperations='LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,"
      + "CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,"
      + "LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,"
      + "CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO', "
      + "backends='REST,SOAP,AMQP,SQL,JPA,JMS,FILE,FTP,SFTP,KAFKA,GRPC,MOCK,MQTT,RABBITMQ,AWSSQS,CASSANDRA,MONGODB,AWSDYNAMODB,AWSS3,AWSSNS,CACHE,"
      + "LANGCHAIN4JAGENT,LANGCHAIN4JEMBEDDING', "
      + "backendsDetails='JSON,SOAP,XML,POSTGRESQL,POSTGRESQL,AVRO,JSON,JSON,JSON,PROTO,GRPC,MOCK,JSON,JSON,JSON,CASSANDRA,MONGODB,AWSDYNAMODB,JSON,"
      + "JSON,CAFFEINE,OPENAI,PGVECTOR', "
      + "backendsOperations='LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,"
      + "LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-REO-UPO-DEO,CRO-REO-UPO-DEO,CRO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,"
      + "LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,"
      + "LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO,"
      + "CRO-CRB-REO-UPO-DEO,CRO,LSO-CRO-CRB-GEO-REO-UPO-DEO'.")
  String generateMicroservice(
      @ToolArg(description = "Maven group ID. Examples: 'com.example', 'nl.company.project', 'io.myorg'") String groupId,
      @ToolArg(description = "Maven artifact ID / service name. Examples: 'order-service', 'payment-api', 'inventory-manager'") String artifactId,
      @ToolArg(description = "Runtime framework: QUARKUS or SPRINGBOOT") String framework,
      @ToolArg(required = false,
          description = "CamelBee archetype version to generate from. Optional — omit it to get the "
              + "generator's default version. Only the versions this generator is configured to "
              + "offer are accepted; any other value is rejected with the list of supported versions."
      ) String camelbeeVersion,
      @ToolArg(description = "Comma-separated INBOUND channels — how work enters the microservice. "
          + "Each interface needs a matching interfacesDetails and interfacesOperations entry. "
          + "API interfaces (EXPOSE a synchronous endpoint that clients call — request/response): "
          + "REST (formats: JSON,XML,AVRO,PROTO; optional auth: OAUTH_K; ops: all 7), "
          + "SOAP (format: SOAP fixed; ops: all 7), "
          + "GRAPHQL (format: GRAPHQL fixed; optional auth: OAUTH_K; ops: all 7), "
          + "GRPC (format: GRPC fixed; ops: all 7), "
          + "MCP (format: MCP fixed; optional auth: OAUTH_K; ops: all 7), "
          + "WEBSOCKET (format: one of JSON,XML,AVRO,PROTO — single format only; optional auth: OAUTH_K; ops: all 7). "
          + "Messaging interfaces (service SUBSCRIBES/CONSUMES from the queue/topic/directory — each message triggers a route): "
          + "FILE (POLLS an input directory for new files; formats: JSON,XML,AVRO,PROTO,CSVJ,CSVX,CSVP,CSVA; ops: CRO,CRB,REO,UPO,DEO), "
          + "FTP (POLLS a remote FTP directory for new files; formats: JSON,XML,AVRO,PROTO,CSVJ,CSVX,CSVP,CSVA; ops: CRO,CRB,REO,UPO,DEO; 4.1.0+), "
          + "SFTP (POLLS a remote SFTP directory for new files; formats: JSON,XML,AVRO,PROTO,CSVJ,CSVX,CSVP,CSVA; ops: CRO,CRB,REO,UPO,DEO; 4.1.0+), "
          + "JMS (listens on a JMS queue; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "AMQP (listens on an AMQP broker; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "KAFKA (SUBSCRIBES to a Kafka topic; formats: JSON,XML,AVRO,PROTO; optional: when AVRO is selected you may also add SCHEMAREGISTRY for Apicurio "
          + "Schema Registry support — set interfacesDetails entry to 'AVRO-SCHEMAREGISTRY'; ops: CRO,CRB,REO,UPO,DEO), "
          + "MQTT (subscribes to an MQTT topic; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "RABBITMQ (listens on a RabbitMQ queue; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO). "
          + "Database interfaces (service POLLS the table/collection on an interval — poll.period config; new rows/docs trigger a route, NOT an exposed DB "
          + "endpoint): "
          + "SQL (polls a SQL table; detail=VENDOR-FORMAT e.g. POSTGRESQL-JSON; vendors: POSTGRESQL,MYSQL,MARIADB,ORACLE,MSSQL,DB2; formats: "
          + "JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "JPA (polls via JPA entity; detail=VENDOR-FORMAT e.g. POSTGRESQL-JSON; vendors: POSTGRESQL,MYSQL,MARIADB,ORACLE,MSSQL,DB2; formats: "
          + "JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "CASSANDRA (polls a Cassandra table; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "MONGODB (polls a MongoDB collection; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO). "
          + "AWS interfaces (service polls/consumes from the AWS resource): "
          + "AWSSQS (polls an SQS queue for messages; formats: JSON,XML; ops: CRO,CRB,REO,UPO,DEO), "
          + "AWSDYNAMODB (polls a DynamoDB table; formats: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "AWSS3 (polls an S3 bucket for new objects; formats: JSON,XML,AVRO,PROTO,CSVJ,CSVX,CSVP,CSVA; ops: CRO,CRB,REO,UPO,DEO). "
          + "CONTENT-TYPE / PAYLOAD MECHANISM — SQL, JPA, CASSANDRA, MONGODB and AWSDYNAMODB poll self-describing records: each row/document/item carries a "
          + "'contentType' column/field/attribute plus a 'payload' column/field, and the chosen FORMAT is how 'payload' is serialized (JSON/XML as text, or "
          + "raw Proto/Avro bytes stored binary — NOT Base64). "
          + "CSV-ENVELOPE FORMATS (CSVJ/CSVX/CSVP/CSVA, used by FILE and AWSS3): each CSV row carries a 'contentType' column and a Base64-encoded 'payload' —"
          + " CSVJ=JSON, CSVX=XML, CSVP=Proto, CSVA=Avro. "
          + "Pure-messaging interfaces (JMS, KAFKA, AMQP, MQTT, RABBITMQ, AWSSQS) do NOT use a contentType field — each message is a single fixed format "
          + "determined by its destination/route. "
          + "Example: 'REST,KAFKA,SQL' (expose REST + subscribe to Kafka + poll SQL table) or 'REST,SOAP,FILE,JMS,GRPC'"
      ) String interfaces,
      @ToolArg(description = "Comma-separated interface details, one per interface (same order as interfaces). "
          + "Use '-' to combine multiple formats/options for one interface. "
          + "Fixed formats: SOAP='SOAP', GRAPHQL='GRAPHQL', GRPC='GRPC', MCP='MCP'. "
          + "REST with auth+formats: 'OAUTH_K-JSON-XML' (OAUTH_K is optional, prepend with -). "
          + "GRAPHQL with auth: 'OAUTH_K-GRAPHQL'. MCP with auth: 'OAUTH_K-MCP'. "
          + "SQL/JPA: 'VENDOR-FORMAT' e.g. 'POSTGRESQL-JSON' or 'MARIADB-AVRO-XML'. "
          + "WEBSOCKET: single format only e.g. 'JSON' or 'XML', with auth 'OAUTH_K-JSON'. "
          + "KAFKA: 'AVRO' or 'AVRO-SCHEMAREGISTRY' (SCHEMAREGISTRY can only be appended when AVRO is selected). "
          + "Examples: "
          + "For 'REST': 'JSON' or 'JSON-XML' or 'OAUTH_K-JSON-XML-AVRO-PROTO'. "
          + "For 'REST,SOAP,KAFKA': 'JSON,SOAP,AVRO'. "
          + "For 'REST,SQL,FILE': 'OAUTH_K-JSON-XML,POSTGRESQL-JSON,JSON-XML-CSVJ'. "
          + "For all 21 interfaces, in the order of the COMPLETE EXAMPLE: "
          + "'OAUTH_K-JSON-XML,SOAP,JSON-XML,JSON-XML,JSON-XML,JSON,POSTGRESQL-JSON,POSTGRESQL-JSON,JSON,AVRO,OAUTH_K-GRAPHQL,"
          + "OAUTH_K-MCP,XML,GRPC,JSON,JSON,JSON,JSON,JSON,JSON,JSON'"
      ) String interfacesDetails,
      @ToolArg(description = "Comma-separated operations per interface (same order as interfaces). "
          + "Use '-' to combine multiple operations for one interface. "
          + "Operations: CRO=Create, LSO=List, GEO=Get, REO=Replace(PUT), UPO=Update(PATCH), DEO=Delete, CRB=BatchCreate. "
          + "API interfaces (REST,SOAP,GRAPHQL,GRPC,MCP,WEBSOCKET) support all 7: LSO-CRO-CRB-GEO-REO-UPO-DEO. "
          + "Messaging/Database/AWS interfaces support 5: CRO-CRB-REO-UPO-DEO (no LSO/GEO). "
          + "Examples: "
          + "For 'REST': 'CRO-LSO-GEO' (create, list, get only). "
          + "For 'REST,KAFKA': 'LSO-CRO-GEO-REO-UPO-DEO,CRO-UPO'. "
          + "For 'REST,SOAP,SQL': 'CRO-LSO-GEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-DEO'"
      ) String interfacesOperations,
      @ToolArg(description = "Comma-separated OUTBOUND channels — where the microservice sends work. "
          + "Each backend needs a matching backendsDetails and backendsOperations entry. "
          + "API backends (service makes outbound synchronous calls — request/response): "
          + "REST (calls a REST API; details: JSON,XML,AVRO,PROTO; ops: all 7), "
          + "SOAP (calls a SOAP endpoint; detail: SOAP; ops: all 7), "
          + "GRPC (calls a gRPC service; detail: GRPC; ops: all 7), "
          + "MOCK (in-memory mock — for testing/development, no external call; detail: MOCK; ops: all 7). "
          + "Messaging backends (service PUBLISHES/SENDS to the queue/topic/file — fire-and-forget, no response): "
          + "FILE (writes to an output directory; details: JSON,XML,AVRO,PROTO; ops: CRO,REO,UPO,DEO — no CRB, no native batch write), "
          + "FTP (uploads to a remote FTP directory; details: JSON,XML,AVRO,PROTO; ops: CRO,REO,UPO,DEO — no CRB; 4.1.0+), "
          + "SFTP (uploads to a remote SFTP directory; details: JSON,XML,AVRO,PROTO; ops: CRO,REO,UPO,DEO — no CRB; 4.1.0+), "
          + "JMS (publishes to a JMS queue; details: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "AMQP (publishes to an AMQP broker; details: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "KAFKA (publishes to a Kafka topic; details: JSON,XML,AVRO,PROTO; optional: when AVRO is selected you may also add SCHEMAREGISTRY for Apicurio "
          + "Schema Registry support — set backendsDetails entry to 'AVRO-SCHEMAREGISTRY'; ops: CRO,CRB,REO,UPO,DEO), "
          + "MQTT (publishes to an MQTT topic; details: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "RABBITMQ (publishes to a RabbitMQ queue; details: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO). "
          + "Database backends (service READS/WRITES the table/collection — full CRUD, not polling): "
          + "SQL (SQL queries and writes; detail: POSTGRESQL,MYSQL,MARIADB,ORACLE,MSSQL,DB2; ops: all 7), "
          + "JPA (JPA entity persistence; detail: POSTGRESQL,MYSQL,MARIADB,ORACLE,MSSQL,DB2; ops: all 7), "
          + "CASSANDRA (CQL reads/writes; detail: CASSANDRA; ops: all 7), "
          + "MONGODB (MongoDB reads/writes; detail: MONGODB; ops: all 7). "
          + "AWS backends (service writes/publishes to the AWS resource): "
          + "AWSSQS (sends messages to an SQS queue; details: JSON,XML; ops: CRO,CRB,REO,UPO,DEO), "
          + "AWSDYNAMODB (reads/writes a DynamoDB table; detail: AWSDYNAMODB; ops: all 7), "
          + "AWSS3 (uploads objects to an S3 bucket; details: JSON,XML,AVRO,PROTO; ops: CRO,CRB,REO,UPO,DEO), "
          + "AWSSNS (publishes to an SNS topic; details: JSON,XML; ops: CRO,CRB,REO,UPO,DEO). "
          + "Cache backend (service stores/retrieves from the cache): "
          + "CACHE (detail: exactly one of REDIS,VALKEY,INFINISPAN,CAFFEINE; ops: CRO,CRB,REO,UPO,DEO — same "
          + "as JMS/AMQP). "
          + "NOTE: CACHE with detail=REDIS or VALKEY does NOT support Quarkus native image builds (JVM only); "
          + "choose INFINISPAN or CAFFEINE for native-compatible caching. "
          + "AI backends (4.1.0+): "
          + "LANGCHAIN4JAGENT (calls an LLM agent; detail: one of OPENAI,ANTHROPIC,MISTRALAI,OLLAMA, optionally with the "
          + "additive MCP flag e.g. 'OPENAI-MCP'; ops: CRO ONLY — an agent call is a "
          + "stateless request/response), "
          + "LANGCHAIN4JEMBEDDING (embeds and searches a vector store; detail: one of QDRANT,WEAVIATE,PGVECTOR,INMEMORY "
          + "; ops: all 7 — built from ADD/SEARCH/REMOVE). "
          + "Example: 'REST,MOCK' or 'REST,SOAP,SQL,KAFKA,CACHE,MOCK' or 'REST,LANGCHAIN4JAGENT'"
      ) String backends,
      @ToolArg(description = "Comma-separated backend details, one per backend (same order as backends). "
          + "Fixed details: SOAP='SOAP', GRPC='GRPC', MOCK='MOCK', CASSANDRA='CASSANDRA', "
          + "MONGODB='MONGODB', AWSDYNAMODB='AWSDYNAMODB'. "
          + "SQL/JPA: JDBC vendor — 'POSTGRESQL', 'MYSQL', 'MARIADB', 'ORACLE', 'MSSQL', 'DB2'. "
          + "CACHE: exactly one of 'REDIS', 'VALKEY', 'INFINISPAN', 'CAFFEINE' "
          + "(REDIS/VALKEY are JVM-only — not native-buildable under Quarkus). "
          + "REST/FILE/FTP/SFTP/JMS/AMQP/MQTT/RABBITMQ/AWSSQS/AWSS3/AWSSNS: data format e.g. 'JSON'. "
          + "LANGCHAIN4JAGENT: exactly one provider — 'OPENAI', 'ANTHROPIC', 'MISTRALAI' or 'OLLAMA', "
          + "optionally with the additive MCP flag, e.g. 'OPENAI-MCP'. The MCP flag makes the generated agent an MCP "
          + "CLIENT: at call time it discovers tools from a REMOTE MCP server and the model may invoke one mid-reasoning. "
          + "This is the OPPOSITE direction from the MCP interface, which makes the generated service an MCP SERVER that "
          + "AI tools call — the two are unrelated and can be combined. Adding the flag appends an mcpServer URL to the "
          + "agent endpoint, adds a langchain4jagent.mcp.url property (env LANGCHAIN4JAGENT_MCP_URL), and adds a stubbed "
          + "MCP server to the integration and black-box compose files. Only add it when the user actually wants the "
          + "agent to call external tools; a plain prompt-in/text-out agent does not need it. "
          + "LANGCHAIN4JEMBEDDING: exactly one vector store — 'PGVECTOR', 'INMEMORY', 'QDRANT', 'WEAVIATE'. "
          + "KAFKA: 'AVRO' or 'AVRO-SCHEMAREGISTRY' (SCHEMAREGISTRY can only be appended when AVRO is selected — for Apicurio Schema Registry support). "
          + "Examples: "
          + "For 'REST,MOCK': 'JSON,MOCK'. "
          + "For 'REST,SOAP,SQL,KAFKA,MOCK': 'JSON,SOAP,POSTGRESQL,PROTO,MOCK'. "
          + "For 'REST,CACHE,MOCK': 'JSON,CAFFEINE,MOCK'. "
          + "For 'REST,LANGCHAIN4JAGENT,LANGCHAIN4JEMBEDDING': 'JSON,OPENAI-MCP,PGVECTOR'. "
          + "For all 23 backends, in the order of the COMPLETE EXAMPLE: "
          + "'JSON,SOAP,XML,POSTGRESQL,POSTGRESQL,AVRO,JSON,JSON,JSON,PROTO,GRPC,MOCK,JSON,JSON,JSON,CASSANDRA,MONGODB,AWSDYNAMODB,JSON,"
          + "JSON,CAFFEINE,OPENAI,PGVECTOR'"
      ) String backendsDetails,
      @ToolArg(description = "Comma-separated operations per backend (same order as backends). "
          + "Use '-' to combine multiple operations. "
          + "OPERATION SUPPORT BY BACKEND TYPE: "
          + "API backends (REST,SOAP,GRPC,MOCK) support all 7: LSO-CRO-CRB-GEO-REO-UPO-DEO. "
          + "Database backends (SQL,JPA,CASSANDRA,MONGODB,AWSDYNAMODB) support all 7: LSO-CRO-CRB-GEO-REO-UPO-DEO. "
          + "Messaging backends (JMS,AMQP,KAFKA,MQTT,RABBITMQ) support 5 only: CRO-CRB-REO-UPO-DEO (no LSO or GEO). "
          + "File-transfer backends (FILE,FTP,SFTP) support 4 only: CRO-REO-UPO-DEO (no LSO, no GEO, and no CRB — "
          + "there is no native batch write). "
          + "AWS messaging backends (AWSSQS,AWSS3,AWSSNS) support 5 only: CRO-CRB-REO-UPO-DEO (no LSO or GEO). "
          + "CACHE backend supports 5 only: CRO-CRB-REO-UPO-DEO (no LSO or GEO). "
          + "LANGCHAIN4JAGENT supports CRO ONLY. "
          + "LANGCHAIN4JEMBEDDING supports all 7: LSO-CRO-CRB-GEO-REO-UPO-DEO. "
          + "Examples: "
          + "For 'REST,MOCK': 'CRO-LSO-GEO,CRO-LSO-GEO'. "
          + "For 'REST,SOAP,SQL,KAFKA,MOCK': 'CRO-LSO-GEO,LSO-CRO-GEO-REO-UPO-DEO,CRO-DEO,CRO-UPO,CRO'. "
          + "For 'MOCK,KAFKA': 'LSO-CRO-CRB-GEO-REO-UPO-DEO,CRO-CRB-REO-UPO-DEO' (note: KAFKA cannot use LSO/GEO). "
          + "For 'MOCK,LANGCHAIN4JAGENT': 'CRO,CRO' (note: LANGCHAIN4JAGENT accepts nothing but CRO)."
      ) String backendsOperations,
      @ToolArg(required = false,
          description = "Which AI-assistant integration files to ship in the generated project. "
              + "Accepts 'all' (default — ship every supported tool), 'none' (omit all AI files), "
              + "or a comma-separated subset of: claude, cursor, codex, opencode, copilot. "
              + "Examples: 'all', 'none', 'claude', 'claude,cursor', 'claude,cursor,codex'. "
              + "If omitted, defaults to 'all'."
      ) String aiTools,
      @ToolArg(required = false,
          description = "Which CI/CD pipeline files to ship in the generated project (4.1.0+). "
              + "Accepts 'none' (default — ship no pipeline files), 'all' (ship every supported "
              + "pipeline), or a comma-separated subset of: github, gitlab, jenkins, azure. "
              + "github -> .github/workflows/build.yml, gitlab -> .gitlab-ci.yml, "
              + "jenkins -> Jenkinsfile, azure -> azure-pipelines.yml. "
              + "Examples: 'none', 'all', 'github', 'github,gitlab'. "
              + "If omitted, defaults to 'none'. Ignored by archetype versions before 4.1.0."
      ) String pipelines,
      @ToolArg(required = false,
          description = "Which deployment manifests to ship in the generated project (4.1.0+). "
              + "Accepts 'none' (default — ship no manifests), 'kubernetes', or 'all'. "
              + "kubernetes -> k8s/deployment.yaml, k8s/service.yaml, k8s/configmap.yaml, "
              + "k8s/secret.yaml. "
              + "Examples: 'none', 'kubernetes', 'all'. "
              + "If omitted, defaults to 'none'. Ignored by archetype versions before 4.1.0."
      ) String deployment
  ) {

    try {
      // Validate parameter consistency before starting a generation
      String validationError = validateParameters(
          groupId, artifactId,
          interfaces, interfacesDetails, interfacesOperations,
          backends, backendsDetails, backendsOperations);
      if (validationError != null) {
        throw new ToolCallException("Invalid configuration: " + validationError);
      }

      // Build project request
      ProjectRequest request = new ProjectRequest();
      request.setGroupId(groupId);
      request.setArtifactId(artifactId);
      request.setFramework(ProjectRequest.FrameworkEnum.fromString(framework));
      request.setCamelbeeVersion(camelbeeVersion);
      request.setInterfaces(interfaces);
      request.setInterfacesDetails(interfacesDetails);
      request.setInterfacesOperations(interfacesOperations);
      request.setBackends(backends);
      request.setBackendsDetails(backendsDetails);
      request.setBackendsOperations(backendsOperations);
      request.setAiTools(aiTools);
      request.setPipelines(pipelines);
      request.setDeployment(deployment);

      // Call the MCP consumer route → central generate pipeline
      var result = fluentProducerTemplate
          .to("direct:mcpGenerateProject")
          .withBody(request)
          .send();

      // Check for ToolCallException from error handler
      if (result.getMessage().getBody() instanceof ToolCallException) {
        throw result.getMessage().getBody(ToolCallException.class);
      }

      if (result.getException() != null) {
        throw new ToolCallException(result.getException().getMessage());
      }

      // Get the ZIP bytes from the response
      byte[] zipBytes = result.getMessage().getBody(byte[].class);
      if (zipBytes == null || zipBytes.length == 0) {
        throw new ToolCallException("Generation failed: no output produced");
      }

      String contentDisposition = result.getMessage().getHeader("Content-Disposition", String.class);
      String filename = artifactId + ".zip";
      if (contentDisposition != null && contentDisposition.contains("filename=")) {
        filename = contentDisposition.replaceAll(".*filename=\"?([^\"]+)\"?.*", "$1");
      }

      String base64Zip = Base64.getEncoder().encodeToString(zipBytes);

      log.info("MCP: Generated microservice '{}' ({} bytes)", artifactId, zipBytes.length);

      Map<String, Object> response = new LinkedHashMap<>();
      response.put("filename", filename);
      response.put("size", zipBytes.length);
      response.put("framework", framework);
      response.put("interfaces", interfaces);
      response.put("backends", backends);
      response.put("zipBase64", base64Zip);
      return objectMapper.writeValueAsString(response);

    } catch (ToolCallException e) {
      throw e;
    } catch (Exception e) {
      log.error("MCP generation failed", e);
      throw new ToolCallException("Generation failed: " + e.getMessage());
    }
  }

  /** True when the hyphen-separated operations entry contains the given operation code. */
  private static boolean containsOp(String operationsEntry, String op) {
    return Arrays.stream(operationsEntry.split("-"))
        .map(String::trim)
        .anyMatch(o -> o.equalsIgnoreCase(op));
  }

  /**
   * Mirrors the UI validate() function in App.jsx.
   * Returns an error message string, or null if everything is valid.
   */
  String validateParameters(
      String groupId, String artifactId,
      String interfaces, String interfacesDetails, String interfacesOperations,
      String backends, String backendsDetails, String backendsOperations) {

    if (groupId == null || groupId.isBlank()) {
      return "groupId is required.";
    }
    if (artifactId == null || artifactId.isBlank()) {
      return "artifactId is required.";
    }
    if (interfaces == null || interfaces.isBlank()) {
      return "At least one interface is required.";
    }
    if (backends == null || backends.isBlank()) {
      return "At least one backend is required.";
    }

    String[] ifcList = interfaces.split(",", -1);
    String[] ifcDetailsList = interfacesDetails != null ? interfacesDetails.split(",", -1) : new String[0];
    String[] ifcOpsList = interfacesOperations != null ? interfacesOperations.split(",", -1) : new String[0];

    String[] bkList = backends.split(",", -1);
    String[] bkDetailsList = backendsDetails != null ? backendsDetails.split(",", -1) : new String[0];
    final String[] bkOpsList = backendsOperations != null ? backendsOperations.split(",", -1) : new String[0];

    if (ifcDetailsList.length != ifcList.length) {
      return String.format(
          "interfaces has %d entries but interfacesDetails has %d — counts must match.",
          ifcList.length, ifcDetailsList.length);
    }
    if (ifcOpsList.length != ifcList.length) {
      return String.format(
          "interfaces has %d entries but interfacesOperations has %d — counts must match.",
          ifcList.length, ifcOpsList.length);
    }
    if (bkDetailsList.length != bkList.length) {
      return String.format(
          "backends has %d entries but backendsDetails has %d — counts must match.",
          bkList.length, bkDetailsList.length);
    }
    if (bkOpsList.length != bkList.length) {
      return String.format(
          "backends has %d entries but backendsOperations has %d — counts must match.",
          bkList.length, bkOpsList.length);
    }

    // AWSSQS and AWSSNS only support JSON and XML
    Set<String> jsonXmlOnly = Set.of("JSON", "XML");

    for (int i = 0; i < ifcList.length; i++) {
      if (ifcList[i].trim().equalsIgnoreCase("AWSSQS")) {
        for (String fmt : ifcDetailsList[i].trim().toUpperCase().split("-")) {
          if (!jsonXmlOnly.contains(fmt.trim())) {
            return String.format(
                "Interface \"AWSSQS\" only supports JSON and XML — \"%s\" is not allowed.",
                fmt.trim());
          }
        }
      }
    }

    for (int i = 0; i < bkList.length; i++) {
      String bkType = bkList[i].trim().toUpperCase();
      if ((bkType.equals("AWSSQS") || bkType.equals("AWSSNS"))
          && !jsonXmlOnly.contains(bkDetailsList[i].trim().toUpperCase())) {
        return String.format(
            "Backend \"%s\" only supports JSON and XML — \"%s\" is not allowed.",
            bkList[i].trim(), bkDetailsList[i].trim());
      }
    }

    // Every interface must have at least one operation
    for (int i = 0; i < ifcList.length; i++) {
      if (ifcOpsList[i].trim().isEmpty()) {
        return String.format(
            "Interface \"%s\" has no operations — add at least one operation (e.g. CRO).",
            ifcList[i].trim());
      }
    }

    // Every backend must have at least one operation
    for (int i = 0; i < bkList.length; i++) {
      if (bkOpsList[i].trim().isEmpty()) {
        return String.format(
            "Backend \"%s\" has no operations — add at least one operation (e.g. CRO).",
            bkList[i].trim());
      }
    }

    // Interfaces where LSO and GEO are not supported (no concept of list-all or get-by-id)
    Set<String> limitedOpInterfaces = Set.of(
        "FILE", "FTP", "SFTP", "JMS", "AMQP", "KAFKA", "MQTT", "RABBITMQ",
        "SQL", "JPA", "CASSANDRA", "MONGODB",
        "AWSSQS", "AWSDYNAMODB", "AWSS3");

    // Backends where LSO and GEO are not supported (fire-and-forget / AWS messaging / cache)
    Set<String> limitedOpBackends = Set.of(
        "FILE", "FTP", "SFTP", "JMS", "AMQP", "KAFKA", "MQTT", "RABBITMQ",
        "AWSSQS", "AWSS3", "AWSSNS", "CACHE");

    // File-transfer backends additionally have no batch write — the archetype generates no CRB
    // producer for them, so accepting CRB here would emit a project that does not compile.
    Set<String> noBatchBackends = Set.of("FILE", "FTP", "SFTP");

    // An agent call is a stateless request/response — CRO is the only meaningful operation.
    Set<String> croOnlyBackends = Set.of("LANGCHAIN4JAGENT");

    Set<String> listGetOps = Set.of("LSO", "GEO");

    for (int i = 0; i < ifcList.length; i++) {
      String ifcType = ifcList[i].trim().toUpperCase();
      if (limitedOpInterfaces.contains(ifcType)) {
        for (String op : ifcOpsList[i].split("-")) {
          String opUpper = op.trim().toUpperCase();
          if (listGetOps.contains(opUpper)) {
            return String.format(
                "Interface \"%s\" does not support the \"%s\" operation — "
                    + "messaging, database, and AWS interfaces only support: CRO, CRB, REO, UPO, DEO.",
                ifcList[i].trim(), opUpper);
          }
        }
      }
    }

    for (int i = 0; i < bkList.length; i++) {
      String bkType = bkList[i].trim().toUpperCase();
      if (limitedOpBackends.contains(bkType)) {
        for (String op : bkOpsList[i].split("-")) {
          String opUpper = op.trim().toUpperCase();
          if (listGetOps.contains(opUpper)) {
            return String.format(
                "Backend \"%s\" does not support the \"%s\" operation — "
                    + "messaging, AWS messaging, and cache backends only support: CRO, CRB, REO, UPO, DEO.",
                bkList[i].trim(), opUpper);
          }
        }
      }

      if (noBatchBackends.contains(bkType) && containsOp(bkOpsList[i], "CRB")) {
        return String.format(
            "Backend \"%s\" does not support the \"CRB\" operation — "
                + "file-transfer backends have no native batch write and only support: "
                + "CRO, REO, UPO, DEO.",
            bkList[i].trim());
      }

      if (croOnlyBackends.contains(bkType)) {
        for (String op : bkOpsList[i].split("-")) {
          String opUpper = op.trim().toUpperCase();
          if (!opUpper.isEmpty() && !opUpper.equals("CRO")) {
            return String.format(
                "Backend \"%s\" does not support the \"%s\" operation — "
                    + "an agent call is a stateless request/response, so CRO is the only "
                    + "supported operation.",
                bkList[i].trim(), opUpper);
          }
        }
      }
    }

    // Collect distinct operation codes from interfaces and backends
    Set<String> ifcOpsSet = Arrays.stream(ifcOpsList)
        .flatMap(entry -> Arrays.stream(entry.split("-")))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .collect(Collectors.toCollection(HashSet::new));

    Set<String> bkOpsSet = Arrays.stream(bkOpsList)
        .flatMap(entry -> Arrays.stream(entry.split("-")))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .collect(Collectors.toCollection(HashSet::new));

    // Every interface operation must be handled by at least one backend
    for (String op : ifcOpsSet) {
      if (!bkOpsSet.contains(op)) {
        return String.format(
            "Operation \"%s\" is used by an interface but no backend handles it — "
                + "add \"%s\" to at least one backend's operations or remove it from the interface.",
            op, op);
      }
    }

    // Every backend operation must be provided by at least one interface
    for (String op : bkOpsSet) {
      if (!ifcOpsSet.contains(op)) {
        return String.format(
            "Operation \"%s\" is handled by a backend but no interface provides it — "
                + "add \"%s\" to at least one interface's operations or remove it from the backend.",
            op, op);
      }
    }

    return null;
  }
}
