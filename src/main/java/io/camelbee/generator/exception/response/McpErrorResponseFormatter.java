package io.camelbee.generator.exception.response;

import io.camelbee.generator.exception.ErrorMeta;
import io.quarkiverse.mcp.server.ToolCallException;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;

/**
 * Error mapper for MCP endpoints.
 * Wraps errors in ToolCallException for MCP protocol error responses.
 */
@ApplicationScoped
@Slf4j
public class McpErrorResponseFormatter implements ResponseFormatter {

  @Override
  public boolean supports(Exchange exchange) {
    String from = exchange.getFromEndpoint().toString();
    return from.contains("mcp");
  }

  @Override
  public int getPriority() {
    return 5; // Higher priority than REST (10)
  }

  @Override
  public void format(Exchange exchange, ErrorMeta meta) {
    log.debug("Handling MCP error - Code: {}, Message: {}", meta.code(), meta.message());
    ToolCallException toolCallException = new ToolCallException(meta.message());
    exchange.getMessage().setBody(toolCallException);
  }
}
