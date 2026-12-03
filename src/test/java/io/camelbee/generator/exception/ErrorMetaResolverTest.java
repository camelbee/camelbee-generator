package io.camelbee.generator.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for ErrorMetaResolver exception → status mapping.
 */
@DisplayName("ErrorMetaResolver Unit Tests")
class ErrorMetaResolverTest {

  @Test
  @DisplayName("IllegalArgumentException → 400 with the original message")
  void test_IllegalArgument_MapsTo400() {
    IllegalArgumentException ex = new IllegalArgumentException("groupId is required");

    ErrorMeta meta = ErrorMetaResolver.resolve(ex);

    assertThat(meta.status()).isEqualTo(ErrorMeta.BAD_REQUEST);
    assertThat(meta.code()).isEqualTo("ERROR-VALIDATION-003");
    assertThat(meta.message()).isEqualTo("groupId is required");
  }

  @Test
  @DisplayName("GeneratorBusyException → 503")
  void test_GeneratorBusy_MapsTo503() {
    ErrorMeta meta = ErrorMetaResolver.resolve(new GeneratorBusyException("busy"));

    assertThat(meta.status()).isEqualTo(ErrorMeta.SERVICE_UNAVAILABLE);
    assertThat(meta.code()).isEqualTo("ERROR-BUSY-001");
  }

  @Test
  @DisplayName("IOException → 500 with a generic message")
  void test_IoException_MapsTo500() {
    ErrorMeta meta = ErrorMetaResolver.resolve(new IOException("/some/internal/path"));

    assertThat(meta.status()).isEqualTo(ErrorMeta.INTERNAL_SERVER_ERROR);
    assertThat(meta.message()).doesNotContain("/some/internal/path");
  }

  @Test
  @DisplayName("Unknown RuntimeException → default 500 without leaking its message")
  void test_UnknownRuntimeException_ReturnsDefault() {
    ErrorMeta meta = ErrorMetaResolver.resolve(new RuntimeException("Maven command failed"));

    assertThat(meta.status()).isEqualTo(ErrorMeta.INTERNAL_SERVER_ERROR);
    assertThat(meta.code()).isEqualTo(ErrorMeta.DEFAULT_CODE);
  }

  @Test
  @DisplayName("Null cause returns default error")
  void test_NullCause_ReturnsDefault() {
    ErrorMeta meta = ErrorMetaResolver.resolve(null);

    assertThat(meta.status()).isEqualTo(ErrorMeta.INTERNAL_SERVER_ERROR);
    assertThat(meta.code()).isEqualTo(ErrorMeta.DEFAULT_CODE);
  }
}
