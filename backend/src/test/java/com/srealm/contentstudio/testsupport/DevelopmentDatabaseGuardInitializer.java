package com.srealm.contentstudio.testsupport;

import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

public class DevelopmentDatabaseGuardInitializer
    implements ApplicationContextInitializer<ConfigurableApplicationContext> {

  private static final Pattern DEVELOPMENT_DATABASE_URL =
      Pattern.compile(
          "^jdbc:postgresql://(?:127\\.0\\.0\\.1|localhost):5432/srealm_content_studio(?:\\?.*)?$",
          Pattern.CASE_INSENSITIVE);

  @Override
  public void initialize(ConfigurableApplicationContext applicationContext) {
    Environment environment = applicationContext.getEnvironment();
    String[] candidates = {
      environment.getProperty("spring.datasource.url"),
      environment.getProperty("spring.datasource.jdbc-url"),
      environment.getProperty("spring.datasource.hikari.jdbc-url"),
      environment.getProperty("SPRING_DATASOURCE_URL")
    };

    for (String candidate : candidates) {
      if (isDevelopmentDatabase(candidate)) {
        throw new IllegalStateException(
            "Tests must not use the development PostgreSQL database. "
                + "Detected spring.datasource URL: "
                + candidate);
      }
    }
  }

  private boolean isDevelopmentDatabase(String url) {
    if (!StringUtils.hasText(url)) {
      return false;
    }

    String normalized = url.trim().toLowerCase(Locale.ROOT);
    return DEVELOPMENT_DATABASE_URL.matcher(normalized).matches();
  }
}
