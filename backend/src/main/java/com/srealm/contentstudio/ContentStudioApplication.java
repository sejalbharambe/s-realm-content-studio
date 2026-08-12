package com.srealm.contentstudio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ContentStudioApplication {

  public static void main(String[] args) {
    SpringApplication.run(ContentStudioApplication.class, args);
  }
}
