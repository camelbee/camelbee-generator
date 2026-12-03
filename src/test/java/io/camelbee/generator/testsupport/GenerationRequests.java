package io.camelbee.generator.testsupport;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Request bodies shared by the integration and black-box tests. Each one is a real generation:
 * the archetype runs and its post-generate script removes everything that was not selected.
 *
 * @author camelbee
 */
public final class GenerationRequests {

  private GenerationRequests() {
  }

  /**
   * Quarkus, REST (JSON) in, MOCK out. The smallest valid project. packageName is REST-only; the
   * MCP tool derives the package from groupId and artifactId and ignores it.
   */
  public static Map<String, Object> quarkusRestToMock(String artifactId) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("groupId", "com.example");
    body.put("artifactId", artifactId);
    body.put("packageName", "com.example.orders");
    body.put("framework", "QUARKUS");
    body.put("interfaces", "REST");
    body.put("interfacesDetails", "JSON");
    body.put("interfacesOperations", "LSO-CRO-GEO");
    body.put("backends", "MOCK");
    body.put("backendsDetails", "MOCK");
    body.put("backendsOperations", "LSO-CRO-GEO");
    return body;
  }

  /** Spring Boot, REST (JSON) and Kafka (Avro) in, AWS S3 (JSON) out. */
  public static Map<String, Object> springBootRestKafkaToS3(String artifactId) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("groupId", "com.example");
    body.put("artifactId", artifactId);
    body.put("packageName", "com.example.orders");
    body.put("framework", "SPRINGBOOT");
    body.put("interfaces", "REST,KAFKA");
    body.put("interfacesDetails", "JSON,AVRO");
    body.put("interfacesOperations", "CRO,CRO");
    body.put("backends", "AWSS3");
    body.put("backendsDetails", "JSON");
    body.put("backendsOperations", "CRO");
    body.put("aiTools", "none");
    return body;
  }

  /** {@link #quarkusRestToMock} with one field replaced. */
  public static Map<String, Object> quarkusRestToMockWith(String field, Object value) {
    Map<String, Object> body = quarkusRestToMock("override-service");
    if (value == null) {
      body.remove(field);
    } else {
      body.put(field, value);
    }
    return body;
  }
}
