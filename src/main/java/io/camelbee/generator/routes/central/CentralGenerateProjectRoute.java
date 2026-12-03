package io.camelbee.generator.routes.central;

import io.camelbee.generator.processor.ArchetypeGeneratorProcessor;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.apache.camel.builder.RouteBuilder;
import org.camelbee.config.CamelBeeRouteConfigurer;

/**
 * Central route for project generation. Both entry points (REST and MCP) end up here.
 *
 * @author camelbee
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CentralGenerateProjectRoute extends RouteBuilder {

  final CamelBeeRouteConfigurer camelBeeRouteConfigurer;
  final ArchetypeGeneratorProcessor archetypeGeneratorProcessor;

  @Override
  public void configure() throws Exception {

    camelBeeRouteConfigurer.configureRoute(this);
    errorHandler(noErrorHandler());

    from("direct:centralGenerateProject").routeId("centralGenerateProjectRoute")
        .process(archetypeGeneratorProcessor).id("archetypeGeneratorEndpoint");
  }
}
