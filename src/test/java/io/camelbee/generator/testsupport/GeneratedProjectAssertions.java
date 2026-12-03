package io.camelbee.generator.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Assertions on the two projects in {@link GenerationRequests}, shared by the integration and
 * black-box tests so both levels check exactly the same contract.
 *
 * @author camelbee
 */
public final class GeneratedProjectAssertions {

  private GeneratedProjectAssertions() {
  }

  /** Checks a project generated from {@link GenerationRequests#quarkusRestToMock}. */
  public static void assertQuarkusRestToMock(GeneratedProject project, String artifactId) {
    final String java = project.javaPackageDir();
    String pom = project.text("pom.xml");
    assertThat(pom)
        .contains("<artifactId>camelbee-quarkus-starter</artifactId>")
        .contains("<artifactId>" + artifactId + "</artifactId>");

    assertThat(project.has("mvnw")).as("Maven wrapper").isTrue();
    assertThat(project.hasDirectory(java + "routes/consumer/rest")).as("REST interface").isTrue();
    assertThat(project.hasDirectory(java + "routes/producer/mock")).as("MOCK backend").isTrue();

    // archetype-post-generate.groovy must remove every technology that was not selected
    assertThat(project.hasDirectory(java + "routes/consumer/kafka")).as("unselected Kafka").isFalse();
    assertThat(project.hasDirectory(java + "routes/producer/sql")).as("unselected SQL").isFalse();
    assertThat(project.hasDirectory(java + "routes/producer/awss3")).as("unselected S3").isFalse();

    // aiTools defaults to "all"; the MCP config points at the self-hosted generator
    assertThat(project.text(".mcp.json")).contains("http://localhost:8090/mcp");
  }

  /** Checks a project generated from {@link GenerationRequests#springBootRestKafkaToS3}. */
  public static void assertSpringBootRestKafkaToS3(GeneratedProject project, String artifactId) {
    final String java = project.javaPackageDir();
    String pom = project.text("pom.xml");
    assertThat(pom)
        .contains("<artifactId>camelbee-springboot-starter</artifactId>")
        .contains("<artifactId>" + artifactId + "</artifactId>");

    assertThat(project.hasDirectory(java + "routes/consumer/rest")).as("REST interface").isTrue();
    assertThat(project.hasDirectory(java + "routes/consumer/kafka")).as("Kafka interface").isTrue();
    assertThat(project.hasDirectory(java + "routes/producer/mock")).as("unselected MOCK").isFalse();

    // The S3 key is built from the caller's transactionId header, so it must be sanitized
    // (CVE-2026-95664: camel-aws2-s3 < 4.22.2 evaluated that header as a Simple expression)
    assertThat(project.text(java + "routes/producer/awss3/AwsS3ProducerRoute.java"))
        .contains("sanitizeKeyPart(transactionId)");

    // aiTools=none
    assertThat(project.has(".mcp.json")).as("AI tool files with aiTools=none").isFalse();
    assertThat(project.hasDirectory(".claude")).as("AI tool files with aiTools=none").isFalse();
  }
}
