package io.camelbee.generator.itest.rest;

import static io.camelbee.generator.testsupport.GeneratedProjectAssertions.assertQuarkusRestToMock;
import static io.camelbee.generator.testsupport.GeneratedProjectAssertions.assertSpringBootRestKafkaToS3;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMock;
import static io.camelbee.generator.testsupport.GenerationRequests.quarkusRestToMockWith;
import static io.camelbee.generator.testsupport.GenerationRequests.springBootRestKafkaToS3;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

import io.camelbee.generator.itest.IntegrationTest;
import io.camelbee.generator.itest.IntegrationTestProfile;
import io.camelbee.generator.testsupport.GeneratedProject;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * POST /api/project/generate, end to end: OpenAPI binding, validation, the real archetype run and
 * the ZIP that comes back.
 *
 * @author camelbee
 */
@QuarkusTest
@TestProfile(IntegrationTestProfile.class)
@DisplayName("Generate Project REST Integration Tests")
class RestGenerateIntegrationTest extends IntegrationTest {

  @Test
  @Order(1)
  @DisplayName("Quarkus REST -> MOCK returns a ZIP with only the selected technologies")
  void generatesQuarkusProject() {
    byte[] zip = given()
        .contentType(ContentType.JSON)
        .body(quarkusRestToMock("itest-quarkus"))
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(200)
        .contentType("application/zip")
        .header("Content-Disposition", containsString("itest-quarkus"))
        .extract().asByteArray();

    GeneratedProject project = GeneratedProject.of(zip);
    assertQuarkusRestToMock(project, "itest-quarkus");
    assertThat(project.javaPackageDir()).as("packageName").isEqualTo("src/main/java/com/example/orders/");
  }

  @Test
  @Order(2)
  @DisplayName("Spring Boot REST+KAFKA -> AWSS3 returns a ZIP with the hardened S3 key")
  void generatesSpringBootProject() {
    byte[] zip = given()
        .contentType(ContentType.JSON)
        .body(springBootRestKafkaToS3("itest-springboot"))
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(200)
        .contentType("application/zip")
        .extract().asByteArray();

    assertSpringBootRestKafkaToS3(GeneratedProject.of(zip), "itest-springboot");
  }

  static Stream<Arguments> invalidRequests() {
    return Stream.of(
        Arguments.of("missing artifactId", quarkusRestToMockWith("artifactId", null), "artifactId"),
        Arguments.of("path traversal in artifactId", quarkusRestToMockWith("artifactId", "../evil"), "artifactId"),
        Arguments.of("shell characters in groupId", quarkusRestToMockWith("groupId", "com.example;rm -rf /"), "groupId"),
        Arguments.of("unsupported archetype version", quarkusRestToMockWith("camelbeeVersion", "0.0.1"), "0.0.1"),
        Arguments.of("operations count mismatch", quarkusRestToMockWith("interfacesOperations", "CRO,CRO"),
            "interfacesOperations"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidRequests")
  @Order(3)
  @DisplayName("Invalid requests are rejected with 400 and a message naming the problem")
  void rejectsInvalidRequests(String description, Map<String, Object> body, String mentioned) {
    given()
        .contentType(ContentType.JSON)
        .body(body)
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(400)
        .contentType(ContentType.JSON)
        .body("code", startsWith("ERROR-"))
        .body("message", containsString(mentioned));
  }

  @Test
  @Order(4)
  @DisplayName("Malformed JSON is rejected with 400")
  void rejectsMalformedJson() {
    given()
        .contentType(ContentType.JSON)
        .body("{\"groupId\": \"com.example\", ")
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(400)
        .body("code", startsWith("ERROR-"));
  }

  @Test
  @Order(5)
  @DisplayName("Generation leaves nothing behind in the workspace")
  void cleansUpWorkspace() throws Exception {
    Path workspace = Path.of("target/itest-workspace");
    if (Files.exists(workspace)) {
      try (var files = Files.walk(workspace)) {
        assertThat(files.filter(Files::isRegularFile).toList())
            .as("files left in the generator workspace")
            .isEmpty();
      }
    }
  }

  @Test
  @Order(6)
  @DisplayName("Health endpoint reports UP")
  void healthIsUp() {
    given().when().get("/health").then().statusCode(200).body("status", equalTo("UP"));
  }
}
