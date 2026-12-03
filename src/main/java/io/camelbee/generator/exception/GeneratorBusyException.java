package io.camelbee.generator.exception;

/**
 * Thrown when every generation slot stays busy for longer than the configured wait.
 * Mapped to HTTP 503 so clients know to retry.
 */
public class GeneratorBusyException extends RuntimeException {

  public GeneratorBusyException(String message) {
    super(message);
  }
}
