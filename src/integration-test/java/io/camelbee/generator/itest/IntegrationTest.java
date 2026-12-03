package io.camelbee.generator.itest;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * Base class for integration tests: the generator runs in-process ({@code @QuarkusTest}) and is
 * called over HTTP exactly like a real client, through REST Assured and the MCP test client.
 *
 * <pre>
 * mvn install # in camelbee-archetype, once per archetype change
 * mvn verify -Dskip.ui=true # here: unit + integration tests
 * </pre>
 *
 * @author camelbee
 */
@TestInstance(Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public abstract class IntegrationTest {

  protected static final String GENERATE_PATH = "/api/project/generate";
}
