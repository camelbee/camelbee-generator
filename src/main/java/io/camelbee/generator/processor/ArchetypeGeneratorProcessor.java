package io.camelbee.generator.processor;

import io.camelbee.generator.exception.GeneratorBusyException;
import io.camelbee.generator.model.api.json.ProjectRequest;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;
import org.apache.camel.Processor;
import org.apache.commons.compress.archivers.zip.UnixStat;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Runs {@code mvn archetype:generate} for a {@link ProjectRequest} and returns the generated
 * project as a ZIP file in the message body.
 */
@ApplicationScoped
@RequiredArgsConstructor
@Slf4j
public class ArchetypeGeneratorProcessor implements Processor {

  /** Archetype version used when neither the request nor the configuration pins one. */
  static final String DEFAULT_ARCHETYPE_VERSION = "4.2.0";

  /** All seven operations - technology-independent, so safe to repeat per entry. */
  private static final String DEFAULT_OPERATIONS = "LSO-CRO-CRB-GEO-REO-UPO-DEO";

  // Technologies that only exist from a given archetype version onwards. Older archetypes have
  // no route templates for these, so they would silently generate a project missing the
  // component rather than failing — reject the combination up front instead.
  private static final Map<String, String> MIN_VERSION_BY_TECH = Map.of(
      "FTP", "4.1.0",
      "SFTP", "4.1.0",
      "LANGCHAIN4JAGENT", "4.1.0",
      "LANGCHAIN4JEMBEDDING", "4.1.0");

  // Generation properties the archetype only declares from a given version onwards.
  private static final Map<String, String> MIN_VERSION_BY_PROPERTY = Map.of(
      "pipelines", "4.1.0",
      "deployment", "4.1.0");

  private static final Pattern JAVA_PACKAGE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");
  private static final Pattern ARTIFACT_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]*");
  private static final Pattern MAVEN_VERSION = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
  private static final Pattern SERVICE_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9]*");

  // Values that mean "the caller did not ask for this feature", so an older archetype is fine.
  private static final Set<String> OPT_OUT_VALUES = Set.of("none", "");

  // Caps how many Maven archetype generations may run in parallel. Each Maven child
  // peaks at ~800 MB RSS, so size this to the memory of the host.
  @ConfigProperty(name = "camelbee-generator.archetype.max-concurrent", defaultValue = "2")
  int maxConcurrent;

  @ConfigProperty(name = "camelbee-generator.archetype.acquire-timeout-seconds", defaultValue = "60")
  int acquireTimeoutSeconds;

  @ConfigProperty(name = "camelbee-generator.archetype.timeout-minutes", defaultValue = "10")
  int timeoutMinutes = 10;

  // Version used when the request does not set camelbeeVersion.
  @ConfigProperty(name = "camelbee-generator.archetype.default-version",
      defaultValue = DEFAULT_ARCHETYPE_VERSION)
  String defaultVersion = DEFAULT_ARCHETYPE_VERSION;

  // Archetype versions callers may request. Each must be resolvable by Maven (installed locally
  // or available remotely). Anything not listed is rejected with a clear message rather than
  // failing later in Maven artifact resolution.
  @ConfigProperty(name = "camelbee-generator.archetype.supported-versions",
      defaultValue = DEFAULT_ARCHETYPE_VERSION)
  List<String> supportedVersions;

  // Command used to run Maven, split on whitespace (e.g. "mvn -s /path/settings.xml").
  @ConfigProperty(name = "camelbee-generator.maven-command", defaultValue = "mvn")
  String mavenCommand = "mvn";

  // Scratch directory for generation runs and ZIP files.
  @ConfigProperty(name = "camelbee-generator.workspace-dir",
      defaultValue = "${java.io.tmpdir}/camelbee-generator")
  String workspaceDir;

  private Semaphore slots;

  @PostConstruct
  void init() {
    slots = new Semaphore(maxConcurrent, true);
    log.info("ArchetypeGeneratorProcessor initialized with max-concurrent={}, acquire-timeout={}s",
        maxConcurrent, acquireTimeoutSeconds);
  }

  /**
   * Build the Maven archetype:generate command line from a ProjectRequest. Validates required
   * fields, applies defaults, and translates each ProjectRequest property into its -D property.
   * Package-private to allow unit testing of command construction without spawning Maven.
   */
  List<String> buildCommand(ProjectRequest request) {
    if (request == null) {
      throw new IllegalArgumentException("Project request cannot be null");
    }
    if (request.getGroupId() == null || request.getGroupId().trim().isEmpty()) {
      throw new IllegalArgumentException("groupId is required");
    }
    if (request.getArtifactId() == null || request.getArtifactId().trim().isEmpty()) {
      throw new IllegalArgumentException("artifactId is required");
    }
    if (request.getVersion() == null || request.getVersion().trim().isEmpty()) {
      request.setVersion("1.0.0-SNAPSHOT");
    }
    // These values end up in file paths and Java sources, so only well-formed values pass.
    requireMatch(request.getGroupId(), JAVA_PACKAGE, "groupId");
    requireMatch(request.getArtifactId(), ARTIFACT_ID, "artifactId");
    requireMatch(request.getVersion(), MAVEN_VERSION, "version");
    if (request.getPackageName() != null) {
      requireMatch(request.getPackageName(), JAVA_PACKAGE, "packageName");
    }
    if (request.getServiceName() != null) {
      requireMatch(request.getServiceName(), SERVICE_NAME, "serviceName");
    }

    List<String> commandParts = new ArrayList<>(Arrays.asList(mavenCommand.trim().split("\\s+")));
    commandParts.add("-B");
    commandParts.add("archetype:generate");
    commandParts.add("-DarchetypeGroupId=io.camelbee");
    commandParts.add("-DarchetypeArtifactId=camelbee-archetype");
    String camelbeeVersion = request.getCamelbeeVersion() != null
        && !request.getCamelbeeVersion().isBlank()
            ? request.getCamelbeeVersion().trim() : defaultVersion;
    validateVersionIsSupported(camelbeeVersion);
    validateVersionSupportsRequest(camelbeeVersion, request);
    commandParts.add("-DarchetypeVersion=" + camelbeeVersion);
    commandParts.add("-DgroupId=" + request.getGroupId());
    commandParts.add("-DartifactId=" + request.getArtifactId());
    commandParts.add("-Dversion=" + request.getVersion());

    String packageName = request.getGroupId() + "." + request.getArtifactId().replace("-", ".");
    commandParts.add("-Dpackage="
        + (request.getPackageName() != null ? request.getPackageName() : packageName));

    commandParts.add("-Dframework="
        + (request.getFramework() != null ? request.getFramework() : "QUARKUS"));
    commandParts.add("-DserviceName="
        + (request.getServiceName() != null ? request.getServiceName() : "camelbeeService"));

    // Details and operations differ in whether a default can be repeated per entry. Operations are
    // technology-independent - DEFAULT_OPERATIONS means "all seven", which is meaningful for any
    // interface or backend - so repeating it is always safe. Details are technology-specific: XML
    // for SOAP, PROTO for GRPC, POSTGRESQL for SQL. No single value is correct for an arbitrary
    // entry, so details are defaulted only for the single-entry case and required beyond it.
    String interfaces = request.getInterfaces() != null ? request.getInterfaces() : "REST";
    int interfaceCount = countEntries(interfaces);
    commandParts.add("-Dinterfaces=" + interfaces);
    commandParts.add("-DinterfacesDetails=" + alignCardinality(request.getInterfacesDetails(),
        interfaceCount == 1 ? "AVRO-JSON-PROTO-XML" : null, interfaceCount,
        "interfacesDetails", "interface"));
    commandParts.add("-DinterfacesOperations=" + alignCardinality(request.getInterfacesOperations(),
        DEFAULT_OPERATIONS, interfaceCount, "interfacesOperations", "interface"));

    String backends = request.getBackends() != null ? request.getBackends() : "REST";
    int backendCount = countEntries(backends);
    commandParts.add("-Dbackends=" + backends);
    // "PROTO" is index 0 of the previous 7-entry default, so a single-backend request that omits
    // this field resolves to exactly what it resolved to before.
    commandParts.add("-DbackendsDetails=" + alignCardinality(request.getBackendsDetails(),
        backendCount == 1 ? "PROTO" : null, backendCount, "backendsDetails", "backend"));
    commandParts.add("-DbackendsOperations=" + alignCardinality(request.getBackendsOperations(),
        DEFAULT_OPERATIONS, backendCount, "backendsOperations", "backend"));

    // AI-assistant integration files: "all" (default), "none", or comma-separated subset of
    // claude, cursor, codex, opencode, copilot.
    commandParts.add("-DaiTools="
        + (request.getAiTools() != null && !request.getAiTools().trim().isEmpty()
            ? request.getAiTools() : "all"));

    // CI/CD pipeline files and deployment manifests only exist from 4.1.0 onwards; older
    // archetypes do not declare the properties, so passing them would be dead weight.
    if (supportsProperty(camelbeeVersion, "pipelines")) {
      // "none" (default), "all", or a comma-separated subset of github, gitlab, jenkins, azure.
      commandParts.add("-Dpipelines=" + valueOrDefault(request.getPipelines(), "none"));
    }
    if (supportsProperty(camelbeeVersion, "deployment")) {
      // "none" (default), "kubernetes", or "all".
      commandParts.add("-Ddeployment=" + valueOrDefault(request.getDeployment(), "none"));
    }

    commandParts.add("-DinteractiveMode=false");
    return commandParts;
  }

  /**
   * Aligns a comma-separated companion list with the list that drives it.
   *
   * <p>__interface_details_operations.vm and __backend_details_operations.vm resolve a value by
   * finding the interface/backend's position in its list and calling {@code get(index)} on the
   * companion list. A companion list that does not line up therefore fails inside template
   * merging, and because that happens in the Maven child process the caller gets a 500 carrying
   * the whole Maven log, 60-90s after the request was accepted.
   *
   * <p>Blank entries are rejected as well: the macros split with {@code split(",")} - no limit
   * argument - which discards trailing empty strings. "JSON," counts as two entries here and one
   * inside the template, so a list ending in an empty entry would pass a pure count check and
   * then throw the very exception the check exists to prevent.
   *
   * @param value    the caller-supplied list, may be null or blank
   * @param fallback value repeated once per driver entry when nothing was supplied, or null
   *                 when no single value is correct for every entry and the caller must
   *                 therefore supply the list itself
   * @param expected number of entries in the driving list
   * @param field    name of the field being aligned, for the error message
   * @param drivenBy name of the driving field, for the error message
   */
  private static String alignCardinality(String value, String fallback, int expected,
      String field, String drivenBy) {
    if (value == null || value.isBlank()) {
      if (fallback == null) {
        throw new IllegalArgumentException(
            field + " is required when there is more than one " + drivenBy
                + " - no single default is correct for every " + drivenBy + " (expected "
                + expected + " entries, one per " + drivenBy + ")");
      }
      return String.join(",", Collections.nCopies(expected, fallback));
    }
    List<String> parts = Arrays.asList(value.split(",", -1));
    if (parts.size() != expected) {
      throw new IllegalArgumentException(
          field + " must have one entry per " + drivenBy + " (expected " + expected
              + ", got " + parts.size() + ")");
    }
    if (parts.stream().anyMatch(String::isBlank)) {
      throw new IllegalArgumentException(
          field + " has an empty entry - every " + drivenBy + " needs a value (got \"" + value
              + "\")");
    }
    return value;
  }

  private static void requireMatch(String value, Pattern pattern, String field) {
    if (!pattern.matcher(value).matches()) {
      throw new IllegalArgumentException(field + " has an invalid format: \"" + value + "\"");
    }
  }

  private static int countEntries(String value) {
    return value.split(",", -1).length;
  }

  private static String valueOrDefault(String value, String fallback) {
    return value != null && !value.trim().isEmpty() ? value.trim() : fallback;
  }

  private static boolean supportsProperty(String version, String property) {
    return compareVersions(version, MIN_VERSION_BY_PROPERTY.get(property)) >= 0;
  }

  /** Rejects a version that this generator is not configured to offer. */
  private void validateVersionIsSupported(String version) {
    List<String> supported = supportedVersions != null && !supportedVersions.isEmpty()
        ? supportedVersions : List.of(defaultVersion);
    if (supported.stream().noneMatch(v -> v.trim().equals(version))) {
      throw new IllegalArgumentException(String.format(
          "CamelBee version '%s' is not available. Supported version(s): %s.",
          version, String.join(", ", supported)));
    }
  }

  /**
   * Rejects requests that name a technology or property the pinned archetype version cannot
   * generate. Without this the older archetype quietly emits a project missing the component.
   */
  private void validateVersionSupportsRequest(String version, ProjectRequest request) {
    List<String> unsupported = new ArrayList<>();

    for (String tech : parseTechnologies(request.getInterfaces(), request.getBackends())) {
      String minVersion = MIN_VERSION_BY_TECH.get(tech);
      if (minVersion != null && compareVersions(version, minVersion) < 0) {
        unsupported.add(tech + " (requires " + minVersion + " or later)");
      }
    }

    MIN_VERSION_BY_PROPERTY.forEach((property, minVersion) -> {
      String value = "pipelines".equals(property) ? request.getPipelines() : request.getDeployment();
      boolean requested = value != null && !OPT_OUT_VALUES.contains(value.trim().toLowerCase());
      if (requested && compareVersions(version, minVersion) < 0) {
        unsupported.add(property + "='" + value.trim() + "' (requires " + minVersion + " or later)");
      }
    });

    if (!unsupported.isEmpty()) {
      throw new IllegalArgumentException(String.format(
          "CamelBee version %s does not support: %s. "
              + "Either set camelbeeVersion to %s, or remove these from the request.",
          version, String.join(", ", unsupported), defaultVersion));
    }
  }

  private static List<String> parseTechnologies(String... commaDelimitedLists) {
    List<String> technologies = new ArrayList<>();
    for (String list : commaDelimitedLists) {
      if (list == null || list.isBlank()) {
        continue;
      }
      for (String entry : list.split(",")) {
        String trimmed = entry.trim().toUpperCase();
        if (!trimmed.isEmpty()) {
          technologies.add(trimmed);
        }
      }
    }
    return technologies;
  }

  /**
   * Compares dot-separated numeric versions. Non-numeric segments compare as 0, and an
   * unparseable or absent version is treated as newest so an unknown value is never blocked
   * here — the archetype resolution itself reports it.
   */
  static int compareVersions(String left, String right) {
    if (left == null || right == null) {
      return 1;
    }
    String[] leftParts = left.split("\\.");
    String[] rightParts = right.split("\\.");
    for (int i = 0; i < Math.max(leftParts.length, rightParts.length); i++) {
      int l = segment(leftParts, i);
      int r = segment(rightParts, i);
      if (l != r) {
        return Integer.compare(l, r);
      }
    }
    return 0;
  }

  private static int segment(String[] parts, int index) {
    if (index >= parts.length) {
      return 0;
    }
    try {
      return Integer.parseInt(parts[index].trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  @Override
  public void process(Exchange exchange) throws Exception {

    ProjectRequest request = exchange.getIn().getBody(ProjectRequest.class);

    // Validate first — before touching the filesystem or taking a slot — so
    // IllegalArgumentException propagates cleanly without a stale runDir
    // being created and without blocking other waiters.
    List<String> commandParts = buildCommand(request);

    // Bound concurrent Maven spawns. Each archetype:generate forks a child JVM
    // that peaks at ~800 MB RSS.
    if (!slots.tryAcquire(acquireTimeoutSeconds, TimeUnit.SECONDS)) {
      log.warn("Archetype generator busy: {} slot(s) in use, queue wait > {}s — rejecting request",
          maxConcurrent, acquireTimeoutSeconds);
      throw new GeneratorBusyException(
          "All generation slots are busy - please retry in about 30 seconds.");
    }
    log.debug("Acquired archetype slot (available={}/{})",
        slots.availablePermits(), maxConcurrent);

    try {

      // Each request gets its own isolated output directory so concurrent requests
      // (even with the same artifactId) never interfere with each other.
      Path runDir = Paths.get(workspaceDir, "runs", UUID.randomUUID().toString());
      Files.createDirectories(runDir);

      // -DoutputDirectory tells Maven exactly where to generate the project.
      commandParts.add("-DoutputDirectory=" + runDir.toAbsolutePath());
      String[] command = commandParts.toArray(new String[0]);

      // Declared before the try so the finally block can delete the ZIP whatever happens.
      String zipFileName = request.getArtifactId() + "-" + UUID.randomUUID() + ".zip";
      String zipFilePath = Paths.get(workspaceDir, "zips", zipFileName).toString();

      try {
        log.info("Executing Maven command: {}", String.join(" ", commandParts));

        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);
        processBuilder.directory(runDir.toFile());

        Process process = processBuilder.start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
          String line;
          while ((line = reader.readLine()) != null) {
            output.append(line).append("\n");
            log.debug("Maven output: {}", line);
          }
        }

        boolean completed = process.waitFor(timeoutMinutes, TimeUnit.MINUTES);

        if (!completed) {
          process.destroyForcibly();
          throw new RuntimeException("Maven command timed out after " + timeoutMinutes + " minutes");
        }

        int exitCode = process.exitValue();
        log.info("Maven command completed with exit code: {}", exitCode);

        if (exitCode != 0) {
          log.error("Maven output:\n{}", output);
          throw new RuntimeException("Maven command failed with exit code " + exitCode
              + " - see the generator log for the Maven output");
        }

        String projectDir = runDir + "/" + request.getArtifactId();

        try {
          zipProject(projectDir, zipFilePath);
          log.info("Project zipped successfully to: " + zipFilePath);
        } catch (Exception e) {
          log.error("Failed to zip project", e);
          throw new RuntimeException("Failed to zip project: " + e.getMessage(), e);
        }

        File zipFile = new File(zipFilePath);
        if (!zipFile.exists() || !zipFile.isFile()) {
          throw new RuntimeException("Zip file not found after creation: " + zipFilePath);
        }

        byte[] zipData = Files.readAllBytes(zipFile.toPath());

        exchange.getMessage().setHeader(Exchange.HTTP_RESPONSE_CODE, 200);
        exchange.getMessage().setHeader("Content-Disposition", "attachment; filename=\"" + zipFileName + "\"");
        exchange.getMessage().setHeader(Exchange.CONTENT_TYPE, "application/zip");
        exchange.getMessage().setHeader(Exchange.CONTENT_LENGTH, zipData.length);
        exchange.getMessage().setBody(zipData);
      } finally {
        // The ZIP is deleted here rather than on the success path: reading it into memory or
        // setting the response can still fail after zipProject wrote it, and the zips directory is
        // not covered by the runDir cleanup below, so such a failure leaked the file permanently.
        try {
          if (Files.deleteIfExists(Paths.get(zipFilePath))) {
            log.info("Zip file deleted successfully: " + zipFilePath);
          }
        } catch (Exception e) {
          log.warn("Failed to delete zip file: " + zipFilePath, e);
        }
        // Always delete the run directory — on success, failure, or timeout.
        try {
          deleteDirectory(runDir);
          log.info("Run directory deleted: " + runDir);
        } catch (Exception e) {
          log.warn("Failed to clean up run directory: " + runDir, e);
        }
      }

    } finally {
      slots.release();
      log.debug("Released archetype slot (available={}/{})",
          slots.availablePermits(), maxConcurrent);
    }
  }

  /**
   * Helper method to zip a directory with proper binary file handling.
   */
  private static void zipProject(String sourceDirectoryPath, String zipFilePath) throws Exception {
    Path sourcePath = Paths.get(sourceDirectoryPath);
    Path zipPath = Paths.get(zipFilePath);

    // Create parent directories if they don't exist
    Files.createDirectories(zipPath.getParent());

    try (ZipArchiveOutputStream zipOutputStream = new ZipArchiveOutputStream(new FileOutputStream(zipFilePath))) {

      // Set encoding to UTF-8 to handle international characters
      zipOutputStream.setEncoding("UTF-8");

      Files.walk(sourcePath)
          .filter(path -> !Files.isDirectory(path))
          .forEach(path -> {
            String entryName = sourcePath.relativize(path).toString();

            // Use ZipArchiveEntry instead of ZipEntry
            ZipArchiveEntry zipEntry = new ZipArchiveEntry(path.toFile(), entryName);

            // Mark as Unix file with proper permissions (binary flag)
            // This prevents Windows from treating it as text and converting line endings
            zipEntry.setUnixMode(0x1A4 | UnixStat.FILE_FLAG); // 0644 (rw-r--r--)

            try {
              zipOutputStream.putArchiveEntry(zipEntry);
              Files.copy(path, zipOutputStream);
              zipOutputStream.closeArchiveEntry();
            } catch (Exception e) {
              log.error("Error adding file to zip: " + path, e);
              throw new RuntimeException("Error creating zip file", e);
            }
          });
    }
  }

  /**
   * Helper method to recursively delete a directory.
   */
  private void deleteDirectory(Path directory) throws Exception {
    if (Files.exists(directory)) {
      Files.walk(directory)
          .sorted((path1, path2) -> path2.compareTo(path1)) // Reverse order to delete files before directories
          .forEach(path -> {
            try {
              Files.delete(path);
            } catch (Exception e) {
              log.warn("Failed to delete path: " + path, e);
            }
          });
    }
  }
}