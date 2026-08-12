package com.srealm.contentstudio.config;

import com.srealm.contentstudio.service.CorsProperties;
import java.util.List;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.filter.CorsFilter;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  private static final List<String> ALLOWED_METHODS =
      List.of("GET", "POST", "PUT", "DELETE", "OPTIONS");
  private static final List<String> ALLOWED_HEADERS = List.of("Content-Type", "Accept", "Origin");

  private final CorsProperties corsProperties;

  public WebConfig(CorsProperties corsProperties) {
    this.corsProperties = corsProperties;
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    applyCorsPolicy(registry.addMapping("/api/**"));
  }

  @Bean
  public FilterRegistrationBean<CorsFilter> corsFilterRegistration() {
    CorsConfigurationSource corsConfigurationSource =
        request -> {
          CorsConfiguration configuration = new CorsConfiguration();
          configuration.setAllowedOrigins(corsProperties.getAllowedOrigins());
          configuration.setAllowedMethods(ALLOWED_METHODS);
          configuration.setAllowedHeaders(ALLOWED_HEADERS);
          return configuration;
        };

    FilterRegistrationBean<CorsFilter> registration =
        new FilterRegistrationBean<>(new CorsFilter(corsConfigurationSource));
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }

  private void applyCorsPolicy(
      org.springframework.web.servlet.config.annotation.CorsRegistration registration) {
    registration
        .allowedOrigins(corsProperties.getAllowedOrigins().toArray(String[]::new))
        .allowedMethods(ALLOWED_METHODS.toArray(String[]::new))
        .allowedHeaders(ALLOWED_HEADERS.toArray(String[]::new));
  }
}
