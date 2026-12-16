package io.camelbee.generator.routes.consumer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Keeps the MCP tool description complete and its examples usable.
 *
 * <p>The description is the only documentation an AI assistant gets. When the archetype gains a
 * technology, these tests fail until the description and every "all technologies" example have it.</p>
 */
@DisplayName("McpTools description unit tests")
class McpToolDescriptionTest {

  private static final Method TOOL = Arrays.stream(McpTools.class.getDeclaredMethods())
      .filter(m -> m.isAnnotationPresent(Tool.class))
      .findFirst()
      .orElseThrow();

  private static final String INTERFACES = "Comma-separated INBOUND channels";
  private static final String INTERFACES_DETAILS = "Comma-separated interface details";
  private static final String BACKENDS = "Comma-separated OUTBOUND channels";
  private static final String BACKENDS_DETAILS = "Comma-separated backend details";

  private static final String COMPLETE_EXAMPLE = after(TOOL.getAnnotation(Tool.class).description(), "COMPLETE EXAMPLE");

  @Test
  @DisplayName("The complete example lists every interface and backend the UI offers")
  void completeExample_coversUiCatalogue() throws IOException {
    String catalogue = Files.readString(Path.of("src/main/webapp/src/data.js"));
    int interfacesStart = catalogue.indexOf("export const INTERFACE_DEFS");
    int backendsStart = catalogue.indexOf("export const BACKEND_DEFS");
    int backendsEnd = catalogue.indexOf("export const", backendsStart + 1);

    assertThat(entries(completeExample("interfaces")))
        .containsExactlyInAnyOrderElementsOf(names(catalogue.substring(interfacesStart, backendsStart)));
    assertThat(entries(completeExample("backends")))
        .containsExactlyInAnyOrderElementsOf(names(catalogue.substring(backendsStart, backendsEnd)));
  }

  @Test
  @DisplayName("The complete example passes the tool's own validation")
  void completeExample_isValid() {
    assertThat(new McpTools().validateParameters("com.example", "test-service",
        completeExample("interfaces"), completeExample("interfacesDetails"), completeExample("interfacesOperations"),
        completeExample("backends"), completeExample("backendsDetails"), completeExample("backendsOperations")))
        .isNull();
  }

  @Test
  @DisplayName("The numbers of interfaces and backends in the text match the complete example")
  void statedCounts_matchCompleteExample() {
    int interfaces = entries(completeExample("interfaces")).size();
    int backends = entries(completeExample("backends")).size();

    assertThat(COMPLETE_EXAMPLE)
        .startsWith("COMPLETE EXAMPLE with all " + interfaces + " interfaces and all " + backends + " backends");
    assertThat(argument(INTERFACES_DETAILS)).contains("For all " + interfaces + " interfaces");
    assertThat(argument(BACKENDS_DETAILS)).contains("For all " + backends + " backends");
  }

  @Test
  @DisplayName("The 'for all' details examples are the same as in the complete example")
  void detailsExamples_matchCompleteExample() {
    assertThat(firstQuoted(after(argument(INTERFACES_DETAILS), "For all ")))
        .isEqualTo(completeExample("interfacesDetails"));
    assertThat(firstQuoted(after(argument(BACKENDS_DETAILS), "For all ")))
        .isEqualTo(completeExample("backendsDetails"));
  }

  @Test
  @DisplayName("Every interface and backend is described, e.g. 'REST (...)'")
  void everyTechnology_isDescribed() {
    assertThat(entries(completeExample("interfaces")))
        .allSatisfy(name -> assertThat(argument(INTERFACES)).containsPattern("\\b" + name + " \\("));
    assertThat(entries(completeExample("backends")))
        .allSatisfy(name -> assertThat(argument(BACKENDS)).containsPattern("\\b" + name + " \\("));
  }

  // ── helpers ──────────────────────────────────────────────────────────────

  private static String completeExample(String parameter) {
    return firstQuoted(after(COMPLETE_EXAMPLE, parameter + "='"));
  }

  // Looked up by how the description starts: parameter names are not kept in the compiled class.
  private static String argument(String descriptionStart) {
    return Arrays.stream(TOOL.getParameters())
        .map(p -> p.getAnnotation(ToolArg.class).description())
        .filter(description -> description.startsWith(descriptionStart))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No tool argument described as: " + descriptionStart));
  }

  private static String after(String text, String marker) {
    int start = text.indexOf(marker);
    assertThat(start).as("'%s' in the tool description", marker).isNotNegative();
    return text.substring(start);
  }

  private static String firstQuoted(String text) {
    Matcher matcher = Pattern.compile("'([^']*)'").matcher(text);
    assertThat(matcher.find()).isTrue();
    return matcher.group(1);
  }

  private static List<String> entries(String commaSeparated) {
    return List.of(commaSeparated.split(","));
  }

  private static List<String> names(String javascript) {
    return Pattern.compile("\\bname: '([A-Z0-9]+)'").matcher(javascript).results()
        .map(result -> result.group(1))
        .toList();
  }
}
