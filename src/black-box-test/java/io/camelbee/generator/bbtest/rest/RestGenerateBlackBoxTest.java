package io.camelbee.generator.bbtest.rest;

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

import io.camelbee.generator.bbtest.BlackBoxTest;
import io.camelbee.generator.testsupport.GeneratedProject;
import io.restassured.http.ContentType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

/**
 * The Docker image, from the outside: the UI is served, both frameworks generate, invalid input
 * is rejected and parallel requests are handled.
 *
 * @author camelbee
 */
@DisplayName("Generate Project REST Black-Box Tests")
class RestGenerateBlackBoxTest extends BlackBoxTest {

  @Test
  @Order(1)
  @DisplayName("Health is UP and the web UI is served at /")
  void servesHealthAndUi() {
    given().when().get("/health").then().statusCode(200).body("status", equalTo("UP"));

    given().when().get("/").then()
        .statusCode(200)
        .contentType(containsString("text/html"))
        .body(containsString("<div id=\"root\">"));
  }

  @Test
  @Order(2)
  @DisplayName("Quarkus REST -> MOCK generates from the archetype baked into the image")
  void generatesQuarkusProject() {
    byte[] zip = given()
        .contentType(ContentType.JSON)
        .body(quarkusRestToMock("bbtest-quarkus"))
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(200)
        .contentType("application/zip")
        .extract().asByteArray();

    assertQuarkusRestToMock(GeneratedProject.of(zip), "bbtest-quarkus");
  }

  @Test
  @Order(3)
  @DisplayName("Spring Boot REST+KAFKA -> AWSS3 generates with the hardened S3 key")
  void generatesSpringBootProject() {
    byte[] zip = given()
        .contentType(ContentType.JSON)
        .body(springBootRestKafkaToS3("bbtest-springboot"))
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(200)
        .contentType("application/zip")
        .extract().asByteArray();

    assertSpringBootRestKafkaToS3(GeneratedProject.of(zip), "bbtest-springboot");
  }

  @Test
  @Order(4)
  @DisplayName("Path traversal in artifactId is rejected with 400")
  void rejectsPathTraversal() {
    given()
        .contentType(ContentType.JSON)
        .body(quarkusRestToMockWith("artifactId", "../evil"))
        .when()
        .post(GENERATE_PATH)
        .then()
        .statusCode(400)
        .body("code", startsWith("ERROR-"))
        .body("message", containsString("artifactId"));
  }

  @Test
  @Order(5)
  @DisplayName("Three parallel requests all succeed (two slots, the third waits for one)")
  void handlesParallelRequests() {
    List<CompletableFuture<byte[]>> requests = new ArrayList<>();
    for (int i = 1; i <= 3; i++) {
      String artifactId = "bbtest-parallel-" + i;
      requests.add(CompletableFuture.supplyAsync(() -> given()
          .contentType(ContentType.JSON)
          .body(quarkusRestToMock(artifactId))
          .when()
          .post(GENERATE_PATH)
          .then()
          .statusCode(200)
          .extract().asByteArray()));
    }

    for (int i = 0; i < requests.size(); i++) {
      GeneratedProject project = GeneratedProject.of(requests.get(i).join());
      assertThat(project.text("pom.xml")).contains("<artifactId>bbtest-parallel-" + (i + 1) + "</artifactId>");
    }
  }
}
