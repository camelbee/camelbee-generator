package io.camelbee.generator.exception.response;

import static org.apache.camel.Exchange.CONTENT_TYPE;
import static org.apache.camel.Exchange.HTTP_RESPONSE_CODE;

import io.camelbee.generator.exception.ErrorMeta;
import io.camelbee.generator.model.domain.Error;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;

/**
 * Error mapper for REST endpoints (platform-http).
 */
@ApplicationScoped
@Slf4j
public class RestErrorResponseFormatter implements ResponseFormatter {

  @Override
  public boolean supports(Exchange exchange) {
    String from = exchange.getFromEndpoint().toString();
    return from.contains("platform-http");
  }

  @Override
  public int getPriority() {
    return 10; // Higher priority for REST endpoints
  }

  @Override
  public void format(Exchange exchange, ErrorMeta meta) {
    Error error = new Error();

    error.setCode(meta.code());
    error.setMessage(meta.message());
    exchange.getMessage().setHeader(HTTP_RESPONSE_CODE, meta.status());

    exchange.getMessage().removeHeader("Content-Disposition");
    exchange.getMessage().setHeader(CONTENT_TYPE, "application/json");

    exchange.getMessage().setBody(error);
  }

}
