package io.camelbee.generator.routes.consumer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pure-Java unit tests for McpTools.validateParameters.
 *
 * <p>No Quarkus or Camel bootstrap needed — validateParameters has no injected
 * dependencies, so new McpTools() is safe to call directly.</p>
 */
@DisplayName("McpTools parameter validation unit tests")
class McpValidationUnitTest {

  private final McpTools subject = new McpTools();

  // ── helpers ──────────────────────────────────────────────────────────────

  private String validate(String groupId, String artifactId,
      String ifc, String ifcDet, String ifcOps,
      String bk, String bkDet, String bkOps) {
    return subject.validateParameters(groupId, artifactId, ifc, ifcDet, ifcOps, bk, bkDet, bkOps);
  }

  // Shorthand for tests that don't care about groupId/artifactId
  private String validate(String ifc, String ifcDet, String ifcOps,
      String bk, String bkDet, String bkOps) {
    return validate("com.example", "test-service", ifc, ifcDet, ifcOps, bk, bkDet, bkOps);
  }

  // ── checks 1 & 2: required top-level fields ───────────────────────────────

  @Test
  @DisplayName("Blank groupId → error")
  void blankGroupId_returnsError() {
    assertThat(validate("  ", "test-service", "REST", "JSON", "CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("groupId");
  }

  @Test
  @DisplayName("Blank artifactId → error")
  void blankArtifactId_returnsError() {
    assertThat(validate("com.example", "  ", "REST", "JSON", "CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("artifactId");
  }

  // ── checks 3 & 4: at least one interface / backend ───────────────────────

  @Test
  @DisplayName("Blank interfaces string → requires at least one interface")
  void blankInterfaces_returnsError() {
    assertThat(validate("  ", "JSON", "CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .containsIgnoringCase("interface");
  }

  @Test
  @DisplayName("Blank backends string → requires at least one backend")
  void blankBackends_returnsError() {
    assertThat(validate("REST", "JSON", "CRO", "  ", "MOCK", "CRO"))
        .isNotNull()
        .containsIgnoringCase("backend");
  }

  // ── checks 5 & 6: count-mismatch errors ──────────────────────────────────

  @Test
  @DisplayName("interfacesDetails has fewer entries than interfaces → count mismatch")
  void interfaceDetailCountMismatch_returnsError() {
    // 2 interfaces, 1 details entry
    assertThat(validate("REST,KAFKA", "JSON", "CRO,CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("interfacesDetails");
  }

  @Test
  @DisplayName("interfacesOperations has fewer entries than interfaces → count mismatch")
  void interfaceOperationsCountMismatch_returnsError() {
    // 2 interfaces, 1 operations entry
    assertThat(validate("REST,KAFKA", "JSON,AVRO", "CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("interfacesOperations");
  }

  @Test
  @DisplayName("backendsDetails has fewer entries than backends → count mismatch")
  void backendDetailCountMismatch_returnsError() {
    // 2 backends, 1 details entry
    assertThat(validate("REST", "JSON", "CRO", "MOCK,REST", "MOCK", "CRO,CRO"))
        .isNotNull()
        .contains("backendsDetails");
  }

  @Test
  @DisplayName("backendsOperations has fewer entries than backends → count mismatch")
  void backendOperationsCountMismatch_returnsError() {
    // 2 backends, 1 operations entry
    assertThat(validate("REST", "JSON", "CRO", "MOCK,REST", "MOCK,JSON", "CRO"))
        .isNotNull()
        .contains("backendsOperations");
  }

  // ── checks 7 & 8: empty-operations entries ────────────────────────────────

  @Test
  @DisplayName("Interface with empty operations entry → error naming that interface")
  void interfaceEmptyOps_returnsError() {
    // "CRO," splits to ["CRO",""] — KAFKA gets empty ops
    assertThat(validate("REST,KAFKA", "JSON,AVRO", "CRO,", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("KAFKA")
        .contains("no operations");
  }

  @Test
  @DisplayName("Backend with empty operations entry → error naming that backend")
  void backendEmptyOps_returnsError() {
    // "CRO," splits to ["CRO",""] — REST gets empty ops
    assertThat(validate("REST", "JSON", "CRO", "MOCK,REST", "MOCK,JSON", "CRO,"))
        .isNotNull()
        .contains("REST")
        .contains("no operations");
  }

  // ── checks 11 & 12: LSO/GEO used on limited-op interface or backend ──────

  @Test
  @DisplayName("Messaging interface (AMQP) with LSO → operation not supported")
  void messagingInterfaceWithLso_returnsError() {
    assertThat(validate("AMQP", "JSON", "CRO-LSO", "MOCK", "MOCK", "CRO-LSO"))
        .isNotNull()
        .contains("AMQP")
        .contains("LSO")
        .contains("does not support");
  }

  @Test
  @DisplayName("Messaging interface (KAFKA) with GEO → operation not supported")
  void messagingInterfaceWithGeo_returnsError() {
    assertThat(validate("KAFKA", "AVRO", "CRO-GEO", "MOCK", "MOCK", "CRO-GEO"))
        .isNotNull()
        .contains("KAFKA")
        .contains("GEO")
        .contains("does not support");
  }

  @Test
  @DisplayName("Messaging backend (KAFKA) with LSO → operation not supported")
  void messagingBackendWithLso_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-LSO", "KAFKA", "AVRO", "CRO-LSO"))
        .isNotNull()
        .contains("KAFKA")
        .contains("LSO")
        .contains("does not support");
  }

  @Test
  @DisplayName("Cache backend with GEO → operation not supported")
  void cacheBackendWithGeo_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-GEO", "CACHE", "CAFFEINE", "CRO-GEO"))
        .isNotNull()
        .contains("CACHE")
        .contains("GEO")
        .contains("does not support");
  }

  @Test
  @DisplayName("AWS messaging backend (AWSSNS) with LSO → operation not supported")
  void awsSnsBackendWithLso_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-LSO", "AWSSNS", "JSON", "CRO-LSO"))
        .isNotNull()
        .contains("AWSSNS")
        .contains("LSO")
        .contains("does not support");
  }

  // ── AWSSQS / AWSSNS format restrictions (JSON and XML only) ──────────────

  @Test
  @DisplayName("AWSSQS backend with AVRO → format not allowed")
  void awsSqsBackendWithAvro_returnsError() {
    assertThat(validate("REST", "JSON", "CRO", "AWSSQS", "AVRO", "CRO"))
        .isNotNull()
        .contains("AWSSQS")
        .contains("AVRO");
  }

  @Test
  @DisplayName("AWSSQS backend with PROTO → format not allowed")
  void awsSqsBackendWithProto_returnsError() {
    assertThat(validate("REST", "JSON", "CRO", "AWSSQS", "PROTO", "CRO"))
        .isNotNull()
        .contains("AWSSQS")
        .contains("PROTO");
  }

  @Test
  @DisplayName("AWSSNS backend with AVRO → format not allowed")
  void awsSnsBackendWithAvro_returnsError() {
    assertThat(validate("REST", "JSON", "CRO", "AWSSNS", "AVRO", "CRO"))
        .isNotNull()
        .contains("AWSSNS")
        .contains("AVRO");
  }

  @Test
  @DisplayName("AWSSQS interface with AVRO → format not allowed")
  void awsSqsInterfaceWithAvro_returnsError() {
    assertThat(validate("AWSSQS", "AVRO", "CRO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("AWSSQS")
        .contains("AVRO");
  }

  @Test
  @DisplayName("AWSSQS backend with JSON → valid")
  void awsSqsBackendWithJson_returnsNull() {
    assertThat(validate("REST", "JSON", "CRO", "AWSSQS", "JSON", "CRO"))
        .isNull();
  }

  @Test
  @DisplayName("AWSSQS backend with XML → valid")
  void awsSqsBackendWithXml_returnsNull() {
    assertThat(validate("REST", "JSON", "CRO", "AWSSQS", "XML", "CRO"))
        .isNull();
  }

  @Test
  @DisplayName("AWSSQS interface with JSON-XML → valid")
  void awsSqsInterfaceWithJsonXml_returnsNull() {
    assertThat(validate("AWSSQS", "JSON-XML", "CRO", "MOCK", "MOCK", "CRO"))
        .isNull();
  }

  @Test
  @DisplayName("Database interface (SQL) with LSO → operation not supported as interface")
  void databaseInterfaceWithLso_returnsError() {
    // SQL as an interface (polling) doesn't expose list-all semantics
    assertThat(validate("SQL", "POSTGRESQL-JSON", "CRO-LSO", "MOCK", "MOCK", "CRO-LSO"))
        .isNotNull()
        .contains("SQL")
        .contains("LSO")
        .contains("does not support");
  }

  // ── archetype 4.1.0 components ───────────────────────────────────────────

  @Test
  @DisplayName("FTP interface with LSO → no query semantics")
  void ftpInterfaceWithLso_returnsError() {
    assertThat(validate("FTP", "JSON", "CRO-LSO", "MOCK", "MOCK", "CRO-LSO"))
        .isNotNull()
        .contains("FTP")
        .contains("LSO")
        .contains("does not support");
  }

  @Test
  @DisplayName("SFTP interface with GEO → no query semantics")
  void sftpInterfaceWithGeo_returnsError() {
    assertThat(validate("SFTP", "JSON", "CRO-GEO", "MOCK", "MOCK", "CRO-GEO"))
        .isNotNull()
        .contains("SFTP")
        .contains("GEO")
        .contains("does not support");
  }

  @Test
  @DisplayName("FTP interface with CRO-CRB-REO-UPO-DEO → valid")
  void ftpInterfaceWithSupportedOps_returnsNull() {
    assertThat(validate("FTP", "JSON", "CRO-CRB-REO-UPO-DEO",
        "MOCK", "MOCK", "CRO-CRB-REO-UPO-DEO")).isNull();
  }

  @Test
  @DisplayName("FILE backend with CRB → no native batch write")
  void fileBackendWithCrb_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-CRB", "FILE", "JSON", "CRO-CRB"))
        .isNotNull()
        .contains("FILE")
        .contains("CRB")
        .contains("does not support");
  }

  @Test
  @DisplayName("SFTP backend with CRB → no native batch write")
  void sftpBackendWithCrb_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-CRB", "SFTP", "JSON", "CRO-CRB"))
        .isNotNull()
        .contains("SFTP")
        .contains("CRB")
        .contains("does not support");
  }

  @Test
  @DisplayName("FTP backend with CRO-REO-UPO-DEO → valid")
  void ftpBackendWithSupportedOps_returnsNull() {
    assertThat(validate("REST", "JSON", "CRO-REO-UPO-DEO",
        "FTP", "JSON", "CRO-REO-UPO-DEO")).isNull();
  }

  @Test
  @DisplayName("LANGCHAIN4JAGENT backend with anything but CRO → stateless request/response only")
  void langchain4jAgentWithNonCroOp_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-UPO",
        "LANGCHAIN4JAGENT", "OPENAI", "CRO-UPO"))
        .isNotNull()
        .contains("LANGCHAIN4JAGENT")
        .contains("UPO")
        .contains("does not support");
  }

  @Test
  @DisplayName("LANGCHAIN4JAGENT backend with CRO only → valid")
  void langchain4jAgentWithCro_returnsNull() {
    assertThat(validate("REST", "JSON", "CRO",
        "LANGCHAIN4JAGENT", "OPENAI-MCP", "CRO")).isNull();
  }

  @Test
  @DisplayName("LANGCHAIN4JEMBEDDING backend accepts the full 7-op set")
  void langchain4jEmbeddingWithAllOps_returnsNull() {
    assertThat(validate("REST", "JSON", "LSO-CRO-CRB-GEO-REO-UPO-DEO",
        "LANGCHAIN4JEMBEDDING", "PGVECTOR", "LSO-CRO-CRB-GEO-REO-UPO-DEO")).isNull();
  }

  // ── checks 9 & 10: cross-group operation-set mismatches ──────────────────

  @Test
  @DisplayName("Interface uses GEO but no backend handles GEO → unconnected interface op")
  void interfaceOpMissingInBackend_returnsError() {
    assertThat(validate("REST", "JSON", "CRO-GEO", "MOCK", "MOCK", "CRO"))
        .isNotNull()
        .contains("GEO")
        .contains("no backend handles it");
  }

  @Test
  @DisplayName("Backend handles DEO but no interface provides DEO → unconnected backend op")
  void backendOpMissingInInterface_returnsError() {
    assertThat(validate("REST", "JSON", "CRO", "MOCK", "MOCK", "CRO-DEO"))
        .isNotNull()
        .contains("DEO")
        .contains("no interface provides it");
  }
}
