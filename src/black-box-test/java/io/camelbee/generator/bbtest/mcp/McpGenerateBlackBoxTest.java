package io.camelbee.generator.bbtest.mcp;

import static io.camelbee.generator.testsupport.GeneratedProjectAssertions.assertQuarkusRestToMock;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMock;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMockWith;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.camelbee.generator.bbtest.BlackBoxTest;
import io.camelbee.generator.testsupport.GeneratedProject;
import io.quarkiverse.mcp.server.test.McpAssured;
import io.quarkiverse.mcp.server.test.McpAssured.McpStreamableTestClient;
import java.time.Duration;
import java.util.Base64;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

/**
 * The Docker image's MCP server at /mcp, used the way an AI assistant uses it.
 *
 * @author camelbee
 */
@DisplayName("MCP Generate Microservice Black-Box Tests")
class McpGenerateBlackBoxTest extends BlackBoxTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  private McpStreamableTestClient client;

  @BeforeAll
  void connect() {
    // McpAssured waits for responses with Awaitility's default timeout (10 s); a real archetype
    // run can take longer.
    Awaitility.setDefaultTimeout(Duration.ofMinutes(3));
    client = McpAssured.newStreamableClient()
        .setBaseUri(baseUri())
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
  @DisplayName("tools/list exposes generateMicroservice")
  void listsGenerateTool() {
    client.when()
        .toolsList(page -> assertThat(page.findByName("generateMicroservice")).isNotNull())
        .thenAssertResults();
  }

  @Test
  @Order(2)
  @DisplayName("tools/call returns the generated project as a base64 ZIP")
  void generatesProject() {
    client.when()
        .toolsCall("generateMicroservice", quarkusRestToMock("mcp-bbtest"), response -> {
          assertThat(response.isError()).as("isError").isFalse();
          JsonNode result = readJson(response.content().getFirst().asText().text());
          byte[] zip = Base64.getDecoder().decode(result.get("zipBase64").asText());
          assertQuarkusRestToMock(GeneratedProject.of(zip), "mcp-bbtest");
        })
        .thenAssertResults();
  }

  @Test
  @Order(3)
  @DisplayName("Invalid parameters come back as a tool error")
  void reportsValidationErrors() {
    client.when()
        .toolsCall("generateMicroservice", quarkusRestToMockWith("interfacesOperations", "CRO,CRO"),
            response -> {
              assertThat(response.isError()).as("isError").isTrue();
              assertThat(response.content().getFirst().asText().text()).contains("interfacesOperations");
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
