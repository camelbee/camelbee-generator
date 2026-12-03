package io.camelbee.generator.itest;

import io.quarkus.test.junit.QuarkusTestProfile;
import java.util.Map;

/**
 * Quarkus profile for the integration tests.
 *
 * <p>Nothing is mocked: every generation runs the real {@code mvn archetype:generate} against the
 * camelbee-archetype version installed in the local Maven repository ({@code mvn install} in
 * camelbee-archetype). No containers are needed.
 *
 * @author camelbee
 */
public class IntegrationTestProfile implements QuarkusTestProfile {

  @Override
  public String getConfigProfile() {
    return "itest";
  }

  @Override
  public Map<String, String> getConfigOverrides() {
    return Map.of(
        "camelbee-generator.workspace-dir", "target/itest-workspace",
        "camelbee-generator.archetype.acquire-timeout-seconds", "300");
  }
}
