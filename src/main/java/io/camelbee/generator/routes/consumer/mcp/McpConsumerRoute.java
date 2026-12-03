package io.camelbee.generator.routes.consumer.mcp;

import io.camelbee.generator.exception.GenericExceptionHandler;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.builder.RouteBuilder;
import org.camelbee.config.CamelBeeRouteConfigurer;

/**
 * MCP Consumer Route for CamelBee project generation.
 * Entry point from MCP tool to the central generate pipeline.
 *
 * @author camelbee
 */
@ApplicationScoped
@RequiredArgsConstructor
@Slf4j
public class McpConsumerRoute extends RouteBuilder {

  final CamelBeeRouteConfigurer camelBeeRouteConfigurer;
  final GenericExceptionHandler genericExceptionHandler;

  @Override
  public void configure() throws Exception {

    camelBeeRouteConfigurer.configureRoute(this);
    errorHandler(genericExceptionHandler.appErrorHandler());

    from("direct:mcpGenerateProject")
        .routeId("mcpGenerateProjectRoute")
        .to("direct:centralGenerateProject");
  }
}
