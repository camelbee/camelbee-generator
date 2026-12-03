package io.camelbee.generator.bbtest;

import io.restassured.RestAssured;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class for black-box tests: the generator runs in its Docker image and is tested only
 * from the outside, over HTTP, exactly as users run it.
 *
 * <pre>
 * # Build the image first (from GitHub main of the archetype, or a local checkout)
 * docker build --build-context archetype=../camelbee-archetype -t camelbee-generator:local .
 *
 * # Run the black-box tests against it
 * mvn verify -Pblack-box-test -Dskip.ui=true
 *
 * # Another image (e.g. the released one), or an already running generator
 * mvn verify -Pblack-box-test -Dskip.ui=true -Dbbtest.image=camelbee/camelbee-generator:4.2.0
 * mvn verify -Pblack-box-test -Dskip.ui=true -Dbbtest.url=http://localhost:8090
 * </pre>
 *
 * @author camelbee
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public abstract class BlackBoxTest {

  protected static final String GENERATE_PATH = "/api/project/generate";

  private static final String IMAGE = System.getProperty("bbtest.image", "camelbee-generator:local");
  private static final String EXTERNAL_URL = System.getProperty("bbtest.url", "");
  private static final int PORT = 8090;

  private static URI baseUri;

  /**
   * The generator's base URI, starting the container on first use. One container serves every
   * black-box test class in the run.
   *
   * @return e.g. http://localhost:54321
   */
  protected static synchronized URI baseUri() {
    if (baseUri == null) {
      if (!EXTERNAL_URL.isBlank()) {
        baseUri = URI.create(EXTERNAL_URL);
      } else {
        GenericContainer<?> generator = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(PORT)
            .withEnv("CAMELBEE_GENERATOR_MAX_CONCURRENT", "2")
            .waitingFor(Wait.forHttp("/health/ready").forPort(PORT)
                .withStartupTimeout(Duration.ofMinutes(3)));
        generator.start();
        Runtime.getRuntime().addShutdownHook(new Thread(generator::stop));
        baseUri = URI.create("http://" + generator.getHost() + ":" + generator.getMappedPort(PORT));
      }
    }
    return baseUri;
  }

  @BeforeAll
  void setupRestAssured() {
    URI uri = baseUri();
    RestAssured.baseURI = uri.getScheme() + "://" + uri.getHost();
    RestAssured.port = uri.getPort();
  }
}
