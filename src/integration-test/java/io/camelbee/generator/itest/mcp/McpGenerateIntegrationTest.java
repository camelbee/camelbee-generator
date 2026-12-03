package io.camelbee.generator.itest.mcp;

import static io.camelbee.generator.testsupport.GeneratedProjectAssertions.assertQuarkusRestToMock;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMock;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMockWith;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.camelbee.generator.itest.IntegrationTest;
import io.camelbee.generator.itest.IntegrationTestProfile;
import io.camelbee.generator.testsupport.GeneratedProject;
import io.quarkiverse.mcp.server.test.McpAssured;
import io.quarkiverse.mcp.server.test.McpAssured.McpStreamableTestClient;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import java.net.URI;
import java.time.Duration;
import java.util.Base64;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

/**
 * The MCP server at /mcp, end to end: tool discovery, a real generation returned as base64, and
 * validation errors surfaced as tool errors (isError) instead of protocol failures.
 *
 * @author camelbee
 */
@QuarkusTest
@TestProfile(IntegrationTestProfile.class)
@DisplayName("MCP Generate Microservice Integration Tests")
class McpGenerateIntegrationTest extends IntegrationTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  private McpStreamableTestClient client;

  @BeforeAll
  void connect() {
    // McpAssured waits for responses with Awaitility's default timeout (10 s); a real archetype
    // run - the first one in a fresh JVM especially - can take longer.
    Awaitility.setDefaultTimeout(Duration.ofMinutes(3));
    // McpAssured.baseUri is only filled in once a test method runs, so pass it explicitly here
    int port = ConfigProvider.getConfig().getValue("quarkus.http.test-port", Integer.class);
    client = McpAssured.newStreamableClient()
        .setBaseUri(URI.create("http://localhost:" + port))
        .build()
        .connect();
  }

  @AfterAll
  void disconnect() {
    if (client != null) {
      client.disconnect();
    }
    Awaitility.reset();
  }

  @Test
  @Order(1)
  @DisplayName("tools/list exposes generateMicroservice with a description")
  void listsGenerateTool() {
    client.when()
        .toolsList(page -> {
          var tool = page.findByName("generateMicroservice");
          assertThat(tool).as("generateMicroservice tool").isNotNull();
          assertThat(tool.description()).contains("Apache Camel");
        })
        .thenAssertResults();
  }

  @Test
  @Order(2)
  @DisplayName("tools/call returns the generated project as a base64 ZIP")
  void generatesProject() {
    client.when()
        .toolsCall("generateMicroservice", quarkusRestToMock("mcp-itest"), response -> {
          assertThat(response.isError()).as("isError").isFalse();
          JsonNode result = readJson(response.content().getFirst().asText().text());
          assertThat(result.get("filename").asText()).startsWith("mcp-itest");
          assertThat(result.get("framework").asText()).isEqualTo("QUARKUS");

          byte[] zip = Base64.getDecoder().decode(result.get("zipBase64").asText());
          assertThat(result.get("size").asInt()).isEqualTo(zip.length);
          assertQuarkusRestToMock(GeneratedProject.of(zip), "mcp-itest");
        })
        .thenAssertResults();
  }

  @Test
  @Order(3)
  @DisplayName("Invalid parameters come back as a tool error naming the problem")
  void reportsValidationErrors() {
    client.when()
        .toolsCall("generateMicroservice", quarkusRestToMockWith("groupId", ""), response -> {
          assertThat(response.isError()).as("isError").isTrue();
          assertThat(response.content().getFirst().asText().text()).contains("groupId");
        })
        .toolsCall("generateMicroservice", quarkusRestToMockWith("artifactId", "../evil"), response -> {
          assertThat(response.isError()).as("isError").isTrue();
          assertThat(response.content().getFirst().asText().text()).contains("artifactId");
        })
        .thenAssertResults();
  }

  private static JsonNode readJson(String text) {
    try {
      return JSON.readTree(text);
    } catch (Exception e) {
      throw new AssertionError("Tool result is not JSON: " + text, e);
    }
  }
}
