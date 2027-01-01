package io.camelbee.generator.config;

import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.quarkus.jackson.JsonMapperBuilderCustomizer;
import jakarta.inject.Singleton;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Customizes the Jackson mapper that Quarkus builds and the Camel routes use.
 */
@Singleton
public class RegisterCustomModuleCustomizer implements JsonMapperBuilderCustomizer {

  /**
   * Customize the mapper.
   *
   * @param builder the mapper builder
   */
  @Override
  public void customize(JsonMapper.Builder builder) {
    DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
    builder.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .changeDefaultPropertyInclusion(inclusion -> inclusion.withValueInclusion(Include.NON_NULL))
        // Keep the fields in the order of the class: Jackson 3 sorts them by name by default
        .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .enable(SerializationFeature.INDENT_OUTPUT)
        .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
        .defaultDateFormat(dateFormat);
  }
}
