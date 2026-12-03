package io.camelbee.generator.routes.consumer.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.camelbee.generator.exception.GenericExceptionHandler;
import io.camelbee.generator.model.api.json.ProjectRequest;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.jackson.JacksonDataFormat;
import org.apache.camel.model.rest.RestBindingMode;
import org.camelbee.config.CamelBeeRouteConfigurer;

/**
 * REST entry point. Endpoints are created from openapi/generator-api.yaml; each operationId
 * maps to a {@code direct:} route below.
 *
 * @author camelbee
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RestConsumerRoute extends RouteBuilder {

  final CamelBeeRouteConfigurer camelBeeRouteConfigurer;
  final GenericExceptionHandler genericExceptionHandler;
  final ObjectMapper objectMapper;

  @Override
  public void configure() throws Exception {

    camelBeeRouteConfigurer.configureRoute(this);
    errorHandler(genericExceptionHandler.appErrorHandler());

    final JacksonDataFormat projectRequestFormat = new JacksonDataFormat(objectMapper, ProjectRequest.class);

    restConfiguration().bindingMode(RestBindingMode.off);

    rest().openApi().specification("openapi/generator-api.yaml").missingOperation("ignore");

    from("direct:generateProject")
        .routeId("generateProjectRoute")
        .unmarshal(projectRequestFormat)
        .to("direct:centralGenerateProject");
  }
}
