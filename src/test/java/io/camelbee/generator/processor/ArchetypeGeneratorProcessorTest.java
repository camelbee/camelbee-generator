package io.camelbee.generator.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.camelbee.generator.model.api.json.ProjectRequest;
import java.util.List;
import java.util.stream.Stream;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for ArchetypeGeneratorProcessor validation logic.
 * Does NOT test actual Maven execution (requires Docker container).
 */
@DisplayName("ArchetypeGeneratorProcessor Unit Tests")
class ArchetypeGeneratorProcessorTest {

  private ArchetypeGeneratorProcessor processor;

  @BeforeEach
  void setUp() {
    processor = new ArchetypeGeneratorProcessor();
    // @ConfigProperty fields are not injected in a plain unit test; mirror the shipped default.
    processor.supportedVersions = List.of("4.2.0");
  }

  @Test
  @DisplayName("Should throw when project request is null")
  void test_Validation_NullRequest_ThrowsException() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setBody(null);

    assertThatThrownBy(() -> processor.process(exchange))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("cannot be null");
  }

  static Stream<Arguments> provideMissingFields() {
    return Stream.of(
        Arguments.of(null, "my-service", "Missing groupId"),
        Arguments.of("", "my-service", "Empty groupId"),
        Arguments.of("  ", "my-service", "Blank groupId"),
        Arguments.of("com.example", null, "Missing artifactId"),
        Arguments.of("com.example", "", "Empty artifactId"),
        Arguments.of("com.example", "  ", "Blank artifactId")
    );
  }

  @ParameterizedTest
  @MethodSource("provideMissingFields")
  @DisplayName("Should throw when required fields are missing")
  void test_Validation_MissingRequiredFields_ThrowsException(String groupId, String artifactId,
      String description) {
    ProjectRequest request = new ProjectRequest();
    request.setGroupId(groupId);
    request.setArtifactId(artifactId);

    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setBody(request);

    assertThatThrownBy(() -> processor.process(exchange))
        .isInstanceOf(IllegalArgumentException.class);
  }

  // --- aiTools parameter ---

  private ProjectRequest validRequest() {
    ProjectRequest request = new ProjectRequest();
    request.setGroupId("com.example");
    request.setArtifactId("my-service");
    return request;
  }

  // --- Companion list cardinality ---
  // __interface_details_operations.vm / __backend_details_operations.vm resolve a value by the
  // interface's position in its list and call get(index) on the companion list. A list that does
  // not line up fails inside template merging, in the Maven child process, so the caller gets a
  // 500 carrying the whole Maven log 60-90s after the request was accepted. Operations default
  // per entry (technology-independent); details must be supplied once there is more than one
  // interface/backend, because no single value is right for an arbitrary technology.

  @Test
  @DisplayName("Single interface and backend defaults resolve as before")
  void test_Cardinality_SingleEntry_DefaultsUnchanged() {
    List<String> cmd = processor.buildCommand(validRequest());

    assertThat(cmd).contains("-DinterfacesDetails=AVRO-JSON-PROTO-XML");
    assertThat(cmd).contains("-DinterfacesOperations=LSO-CRO-CRB-GEO-REO-UPO-DEO");
    // Index 0 of the old 7-entry default, which is what a single backend resolved to.
    assertThat(cmd).contains("-DbackendsDetails=PROTO");
    assertThat(cmd).contains("-DbackendsOperations=LSO-CRO-CRB-GEO-REO-UPO-DEO");
  }

  @Test
  @DisplayName("Omitted operations lists are expanded to one default per entry")
  void test_Cardinality_OperationsDefaults_ExpandToDriverCount() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,JMS,KAFKA");
    request.setInterfacesDetails("JSON,AVRO,AVRO");
    request.setBackends("REST,SOAP");
    request.setBackendsDetails("JSON,SOAP");

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains(
        "-DinterfacesOperations=LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO,"
            + "LSO-CRO-CRB-GEO-REO-UPO-DEO");
    assertThat(cmd).contains(
        "-DbackendsOperations=LSO-CRO-CRB-GEO-REO-UPO-DEO,LSO-CRO-CRB-GEO-REO-UPO-DEO");
  }

  @Test
  @DisplayName("Matching caller-supplied companion lists pass through verbatim")
  void test_Cardinality_MatchingLists_PassThrough() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,SOAP");
    request.setInterfacesDetails("JSON,XML");
    request.setInterfacesOperations("LSO-CRO,GEO");

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DinterfacesDetails=JSON,XML");
    assertThat(cmd).contains("-DinterfacesOperations=LSO-CRO,GEO");
  }

  @Test
  @DisplayName("A long multi-technology request passes through unchanged")
  void test_Cardinality_ManyEntriesWithDashes_PassThrough() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,SOAP,FILE,GRPC");
    // Dashes separate values inside one entry and must never be treated as a delimiter.
    request.setInterfacesDetails(
        "OAUTH_K-AVRO-JSON-PROTO-XML,SOAP,AVRO-JSON-PROTO-XML-CSVJ-CSVX-CSVP-CSVA,GRPC");
    request.setBackends("REST,KAFKA,SQL,CACHE");
    request.setBackendsDetails("JSON,AVRO-SR,POSTGRESQL,INFINISPAN");

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains(
        "-DinterfacesDetails=OAUTH_K-AVRO-JSON-PROTO-XML,SOAP,"
            + "AVRO-JSON-PROTO-XML-CSVJ-CSVX-CSVP-CSVA,GRPC");
    assertThat(cmd).contains("-DbackendsDetails=JSON,AVRO-SR,POSTGRESQL,INFINISPAN");
  }

  @Test
  @DisplayName("Omitted interfacesDetails is rejected once there is more than one interface")
  void test_Cardinality_OmittedInterfacesDetails_MultipleInterfaces_Rejected() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,JMS,KAFKA");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interfacesDetails")
        .hasMessageContaining("more than one interface");
  }

  @Test
  @DisplayName("Omitted backendsDetails is rejected once there is more than one backend")
  void test_Cardinality_OmittedBackendsDetails_MultipleBackends_Rejected() {
    ProjectRequest request = validRequest();
    request.setBackends("MONGODB,CACHE");

    // Previously the 7-entry default silently gave MONGODB "PROTO" and CACHE "SOAP".
    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("backendsDetails")
        .hasMessageContaining("more than one backend");
  }

  @Test
  @DisplayName("Too few interfacesDetails is rejected with a message naming the counts")
  void test_Cardinality_ShortInterfacesDetails_Rejected() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,JMS");
    request.setInterfacesDetails("JSON");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interfacesDetails")
        .hasMessageContaining("expected 2")
        .hasMessageContaining("got 1");
  }

  @Test
  @DisplayName("Too many interfacesDetails is rejected")
  void test_Cardinality_LongInterfacesDetails_Rejected() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST");
    request.setInterfacesDetails("JSON,XML");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interfacesDetails")
        .hasMessageContaining("expected 1")
        .hasMessageContaining("got 2");
  }

  @Test
  @DisplayName("Too few backendsOperations is rejected")
  void test_Cardinality_ShortBackendsOperations_Rejected() {
    ProjectRequest request = validRequest();
    request.setBackends("REST,SOAP");
    request.setBackendsDetails("JSON,SOAP");
    request.setBackendsOperations("LSO-CRO");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("backendsOperations")
        .hasMessageContaining("one entry per backend");
  }

  @Test
  @DisplayName("A trailing empty entry is rejected")
  void test_Cardinality_TrailingBlankEntry_Rejected() {
    ProjectRequest request = validRequest();
    request.setBackends("REST,SOAP");
    request.setBackendsDetails("JSON,");

    // Counts as two entries here but one inside the template, because the macro splits without a
    // limit argument and drops the trailing empty - the hole a pure count check would miss.
    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("backendsDetails")
        .hasMessageContaining("empty entry");
  }

  @Test
  @DisplayName("An empty entry in the middle is rejected")
  void test_Cardinality_BlankEntryInMiddle_Rejected() {
    ProjectRequest request = validRequest();
    request.setInterfaces("REST,JMS,KAFKA");
    request.setInterfacesDetails("JSON,,AVRO");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("interfacesDetails")
        .hasMessageContaining("empty entry");
  }

  @ParameterizedTest
  @DisplayName("aiTools defaults to 'all' when null, empty, or blank")
  @ValueSource(strings = {"", "   ", "\t"})
  void test_AiTools_DefaultsToAll_WhenMissingOrBlank(String aiTools) {
    ProjectRequest request = validRequest();
    request.setAiTools(aiTools);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DaiTools=all");
  }

  @Test
  @DisplayName("aiTools defaults to 'all' when null")
  void test_AiTools_DefaultsToAll_WhenNull() {
    ProjectRequest request = validRequest();
    request.setAiTools(null);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DaiTools=all");
  }

  @ParameterizedTest
  @DisplayName("aiTools is passed through verbatim when set")
  @ValueSource(strings = {"none", "claude", "claude,cursor", "claude,cursor,codex,opencode,copilot"})
  void test_AiTools_PassedThrough_WhenSet(String aiTools) {
    ProjectRequest request = validRequest();
    request.setAiTools(aiTools);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DaiTools=" + aiTools);
  }

  // --- input format validation ---

  @ParameterizedTest
  @DisplayName("artifactId values that could escape the run directory are rejected")
  @ValueSource(strings = {"../evil", "a/b", "a\\b", "..", "-flag", "name with space"})
  void test_ArtifactId_InvalidFormat_Rejected(String artifactId) {
    ProjectRequest request = validRequest();
    request.setArtifactId(artifactId);

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("artifactId");
  }

  @ParameterizedTest
  @DisplayName("groupId values that are not Java package names are rejected")
  @ValueSource(strings = {"com/example", "com..example", ".com", "com.example;rm", "1com"})
  void test_GroupId_InvalidFormat_Rejected(String groupId) {
    ProjectRequest request = validRequest();
    request.setGroupId(groupId);

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("groupId");
  }

  @Test
  @DisplayName("Invalid packageName, serviceName and version are rejected")
  void test_OptionalFields_InvalidFormat_Rejected() {
    ProjectRequest badPackage = validRequest();
    badPackage.setPackageName("com/example");
    assertThatThrownBy(() -> processor.buildCommand(badPackage)).hasMessageContaining("packageName");

    ProjectRequest badService = validRequest();
    badService.setServiceName("my-service");
    assertThatThrownBy(() -> processor.buildCommand(badService)).hasMessageContaining("serviceName");

    ProjectRequest badVersion = validRequest();
    badVersion.setVersion("1.0/../x");
    assertThatThrownBy(() -> processor.buildCommand(badVersion)).hasMessageContaining("version");
  }

  @Test
  @DisplayName("The configured Maven command is split into separate arguments")
  void test_MavenCommand_SplitOnWhitespace() {
    processor.mavenCommand = "mvn -s /deployments/.m2/settings.xml";

    List<String> cmd = processor.buildCommand(validRequest());

    assertThat(cmd.subList(0, 5))
        .containsExactly("mvn", "-s", "/deployments/.m2/settings.xml", "-B", "archetype:generate");
  }

  // --- camelbeeVersion parameter ---

  @Test
  @DisplayName("camelbeeVersion defaults to 4.2.0 when null")
  void test_CamelbeeVersion_DefaultsToConfiguredDefault_WhenNull() {
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion(null);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DarchetypeVersion=4.2.0");
  }

  @Test
  @DisplayName("camelbeeVersion is passed through verbatim when it is a shipped version")
  void test_CamelbeeVersion_PassedThrough_WhenSet() {
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("4.2.0");

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-DarchetypeVersion=4.2.0");
  }

  @ParameterizedTest
  @DisplayName("Versions whose archetype jar is not shipped are rejected")
  @ValueSource(strings = {"3.1.2", "3.2.1", "9.9.9"})
  void test_CamelbeeVersion_RejectedWhenNotShipped(String camelbeeVersion) {
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion(camelbeeVersion);

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(camelbeeVersion)
        .hasMessageContaining("is not available")
        .hasMessageContaining("4.2.0");
  }

  @Test
  @DisplayName("Shipping an extra version is configuration only — no code change")
  void test_CamelbeeVersion_AcceptedWhenConfigured() {
    processor.supportedVersions = List.of("3.2.1", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.2.1");

    assertThat(processor.buildCommand(request)).contains("-DarchetypeVersion=3.2.1");
  }

  // --- version-aware technology gating ---

  @ParameterizedTest
  @DisplayName("4.1.0-only technologies are rejected on older archetype versions")
  @ValueSource(strings = {"FTP", "SFTP", "LANGCHAIN4JAGENT", "LANGCHAIN4JEMBEDDING"})
  void test_NewTech_RejectedOnOldVersion(String tech) {
    processor.supportedVersions = List.of("3.2.1", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.2.1");
    request.setBackends("REST," + tech);

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tech)
        .hasMessageContaining("does not support")
        .hasMessageContaining("4.1.0");
  }

  @Test
  @DisplayName("4.1.0-only interfaces are rejected on older archetype versions")
  void test_NewInterface_RejectedOnOldVersion() {
    processor.supportedVersions = List.of("3.1.2", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.1.2");
    request.setInterfaces("REST,SFTP");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("SFTP");
  }

  @ParameterizedTest
  @DisplayName("4.1.0-only technologies are accepted on 4.1.0 and later")
  @ValueSource(strings = {"4.1.0", "4.2.0", "5.0.0"})
  void test_NewTech_AcceptedOnNewVersion(String version) {
    processor.supportedVersions = List.of("4.1.0", "4.2.0", "5.0.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion(version);
    request.setBackends("REST,LANGCHAIN4JAGENT,SFTP");
    request.setBackendsDetails("JSON,JSON,JSON");

    assertThat(processor.buildCommand(request))
        .contains("-Dbackends=REST,LANGCHAIN4JAGENT,SFTP");
  }

  @Test
  @DisplayName("Requesting pipelines on an older version is rejected")
  void test_Pipelines_RejectedOnOldVersion() {
    processor.supportedVersions = List.of("3.2.1", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.2.1");
    request.setPipelines("github");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("pipelines")
        .hasMessageContaining("4.1.0");
  }

  @Test
  @DisplayName("Requesting deployment on an older version is rejected")
  void test_Deployment_RejectedOnOldVersion() {
    processor.supportedVersions = List.of("3.2.1", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.2.1");
    request.setDeployment("kubernetes");

    assertThatThrownBy(() -> processor.buildCommand(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("deployment")
        .hasMessageContaining("4.1.0");
  }

  @ParameterizedTest
  @DisplayName("Opting out of pipelines/deployment stays valid on older versions")
  @ValueSource(strings = {"none", "NONE", "  "})
  void test_OptedOutProperties_AllowedOnOldVersion(String value) {
    processor.supportedVersions = List.of("3.2.1", "4.1.0");
    ProjectRequest request = validRequest();
    request.setCamelbeeVersion("3.2.1");
    request.setPipelines(value);
    request.setDeployment(value);

    List<String> cmd = processor.buildCommand(request);

    // The older archetype does not declare these properties, so they are not passed at all.
    assertThat(cmd).noneMatch(part -> part.startsWith("-Dpipelines="));
    assertThat(cmd).noneMatch(part -> part.startsWith("-Ddeployment="));
  }

  @Test
  @DisplayName("compareVersions orders dot-separated versions numerically")
  void test_CompareVersions() {
    assertThat(ArchetypeGeneratorProcessor.compareVersions("4.1.0", "4.1.0")).isZero();
    assertThat(ArchetypeGeneratorProcessor.compareVersions("3.2.1", "4.1.0")).isNegative();
    assertThat(ArchetypeGeneratorProcessor.compareVersions("4.10.0", "4.9.0")).isPositive();
    assertThat(ArchetypeGeneratorProcessor.compareVersions("4.1", "4.1.0")).isZero();
  }

  // --- pipelines parameter ---

  @ParameterizedTest
  @DisplayName("pipelines defaults to 'none' when empty or blank")
  @ValueSource(strings = {"", "   ", "\t"})
  void test_Pipelines_DefaultsToNone_WhenBlank(String pipelines) {
    ProjectRequest request = validRequest();
    request.setPipelines(pipelines);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Dpipelines=none");
  }

  @Test
  @DisplayName("pipelines defaults to 'none' when null")
  void test_Pipelines_DefaultsToNone_WhenNull() {
    ProjectRequest request = validRequest();
    request.setPipelines(null);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Dpipelines=none");
  }

  @ParameterizedTest
  @DisplayName("pipelines is passed through verbatim when set")
  @ValueSource(strings = {"all", "github", "github,gitlab", "github,gitlab,jenkins,azure"})
  void test_Pipelines_PassedThrough_WhenSet(String pipelines) {
    ProjectRequest request = validRequest();
    request.setPipelines(pipelines);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Dpipelines=" + pipelines);
  }

  // --- deployment parameter ---

  @ParameterizedTest
  @DisplayName("deployment defaults to 'none' when empty or blank")
  @ValueSource(strings = {"", "   ", "\t"})
  void test_Deployment_DefaultsToNone_WhenBlank(String deployment) {
    ProjectRequest request = validRequest();
    request.setDeployment(deployment);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Ddeployment=none");
  }

  @Test
  @DisplayName("deployment defaults to 'none' when null")
  void test_Deployment_DefaultsToNone_WhenNull() {
    ProjectRequest request = validRequest();
    request.setDeployment(null);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Ddeployment=none");
  }

  @ParameterizedTest
  @DisplayName("deployment is passed through verbatim when set")
  @ValueSource(strings = {"kubernetes", "all"})
  void test_Deployment_PassedThrough_WhenSet(String deployment) {
    ProjectRequest request = validRequest();
    request.setDeployment(deployment);

    List<String> cmd = processor.buildCommand(request);

    assertThat(cmd).contains("-Ddeployment=" + deployment);
  }
}
