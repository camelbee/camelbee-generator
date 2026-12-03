package io.camelbee.generator.testsupport;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * A generated project ZIP, read into memory so tests can assert on its files.
 *
 * <p>Shared by the integration tests (generator running in-process) and the black-box tests
 * (generator running in its Docker image): both download the same ZIP and check the same things.
 *
 * @author camelbee
 */
public final class GeneratedProject {

  private final Map<String, byte[]> files;

  private GeneratedProject(Map<String, byte[]> files) {
    this.files = files;
  }

  /**
   * Reads a ZIP produced by the generator.
   *
   * @param zip the ZIP bytes
   * @return the project, with one entry per file (directories are skipped)
   */
  public static GeneratedProject of(byte[] zip) {
    Map<String, byte[]> files = new LinkedHashMap<>();
    try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
      ZipEntry entry;
      while ((entry = in.getNextEntry()) != null) {
        if (!entry.isDirectory()) {
          files.put(entry.getName(), in.readAllBytes());
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Not a readable ZIP", e);
    }
    return new GeneratedProject(files);
  }

  public Set<String> paths() {
    return Collections.unmodifiableSet(files.keySet());
  }

  public int size() {
    return files.size();
  }

  public boolean has(String path) {
    return files.containsKey(path);
  }

  /** True when any file lives under the given directory (e.g. "src/main/java/com/example/"). */
  public boolean hasDirectory(String directory) {
    String prefix = directory.endsWith("/") ? directory : directory + "/";
    return files.keySet().stream().anyMatch(p -> p.startsWith(prefix));
  }

  /**
   * The base package directory, e.g. "src/main/java/com/example/orders/": the directory that
   * holds the generated routes/ package.
   *
   * @return the directory, ending with "/"
   */
  public String javaPackageDir() {
    return files.keySet().stream()
        .filter(p -> p.startsWith("src/main/java/") && p.contains("/routes/"))
        .map(p -> p.substring(0, p.indexOf("/routes/") + 1))
        .findFirst()
        .orElseThrow(() -> new AssertionError("Generated project has no routes package; files: "
            + files.keySet()));
  }

  /**
   * Returns a file's content as UTF-8 text.
   *
   * @param path path inside the ZIP
   * @return the content
   */
  public String text(String path) {
    byte[] content = files.get(path);
    if (content == null) {
      throw new AssertionError("Generated project has no " + path + "; files: " + files.keySet());
    }
    return new String(content, StandardCharsets.UTF_8);
  }
}
