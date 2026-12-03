package io.camelbee.generator.routes;

import io.quarkus.test.junit.QuarkusTestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.camel.CamelContext;
import org.apache.camel.FluentProducerTemplate;
import org.apache.camel.quarkus.test.CamelQuarkusTestSupport;
import org.apache.commons.io.IOUtils;

/**
 * Abstract base class for Camel route unit testing.
 *
 * @author camelbee
 */
public abstract class UnitTest extends CamelQuarkusTestSupport implements QuarkusTestProfile {

  @Inject
  protected FluentProducerTemplate fluentProducerTemplate;

  @Inject
  protected CamelContext camelContext;

  /**
   * Reads resource files from the classpath.
   *
   * @param path The resource path (relative to classpath)
   * @return The content of the resource as a string
   * @throws IOException If the resource cannot be read
   */
  protected String readResource(String path) throws IOException {
    return IOUtils.resourceToString(path, StandardCharsets.UTF_8);
  }

  @Override
  public String getConfigProfile() {
    return "test";
  }

}
