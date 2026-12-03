package io.camelbee.generator.routes.central;

import static org.assertj.core.api.Assertions.assertThat;

import io.camelbee.generator.model.api.json.ProjectRequest;
import io.camelbee.generator.processor.ArchetypeGeneratorProcessor;
import io.camelbee.generator.routes.UnitTest;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import org.apache.camel.EndpointInject;
import org.apache.camel.Exchange;
import org.apache.camel.builder.AdviceWith;
import org.apache.camel.component.mock.MockEndpoint;
import org.camelbee.config.CamelBeeRouteConfigurer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

/**
 * Unit tests for CentralGenerateProjectRoute. The archetype generator is replaced with a mock
 * so no Maven process is started.
 */
@QuarkusTest
@TestProfile(CentralGenerateProjectRouteUnitTest.class)
@TestInstance(Lifecycle.PER_CLASS)
@DisplayName("CentralGenerateProjectRoute Unit Tests")
public class CentralGenerateProjectRouteUnitTest extends UnitTest {

  @EndpointInject(value = "mock:archetypeGeneratorEndpoint")
  protected MockEndpoint mockArchetypeGenerator;

  @Inject
  CamelBeeRouteConfigurer camelBeeRouteConfigurer;

  @Inject
  ArchetypeGeneratorProcessor archetypeGeneratorProcessor;

  @BeforeAll
  public void setup() throws Exception {
    camelContext.addRoutes(
        new CentralGenerateProjectRoute(camelBeeRouteConfigurer, archetypeGeneratorProcessor));
    AdviceWith.adviceWith(camelContext, "centralGenerateProjectRoute", a -> a.weaveById("archetypeGeneratorEndpoint").replace().to(
        "mock:archetypeGeneratorEndpoint"));
    camelContext.start();
  }

  @BeforeEach
  public void resetMocks() {
    mockArchetypeGenerator.reset();
  }

  @Test
  @DisplayName("Request reaches the generator and its ZIP response is returned")
  void test_GenerateProject_ReachesGenerator() throws Exception {
    byte[] zip = new byte[]{'P', 'K', 3, 4};
    mockArchetypeGenerator.expectedMessageCount(1);
    mockArchetypeGenerator.whenAnyExchangeReceived(e -> {
      e.getMessage().setHeader(Exchange.CONTENT_TYPE, "application/zip");
      e.getMessage().setBody(zip);
    });

    ProjectRequest request = new ProjectRequest();
    request.setGroupId("com.example");
    request.setArtifactId("order-service");

    Exchange result = fluentProducerTemplate
        .to("direct:centralGenerateProject")
        .withBody(request)
        .send();

    mockArchetypeGenerator.assertIsSatisfied();
    assertThat(result.getException()).isNull();
    assertThat(result.getMessage().getBody(byte[].class)).isEqualTo(zip);
    assertThat(mockArchetypeGenerator.getExchanges().get(0).getIn().getBody(ProjectRequest.class)
        .getArtifactId()).isEqualTo("order-service");
  }

  @Test
  @DisplayName("A generator failure propagates to the caller")
  void test_GenerateProject_GeneratorFails_PropagatesException() throws Exception {
    mockArchetypeGenerator.expectedMessageCount(1);
    mockArchetypeGenerator.whenAnyExchangeReceived(e -> {
      throw new IllegalArgumentException("groupId is required");
    });

    Exchange result = fluentProducerTemplate
        .to("direct:centralGenerateProject")
        .withBody(new ProjectRequest())
        .send();

    mockArchetypeGenerator.assertIsSatisfied();
    assertThat(result.getException()).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("groupId is required");
  }
}
