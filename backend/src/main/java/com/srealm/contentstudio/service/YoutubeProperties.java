package com.srealm.contentstudio.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.youtube")
public record YoutubeProperties(
    String clientId,
    String clientSecret,
    String redirectUri,
    String frontendSettingsUri,
    String tokenEncryptionKey,
    String defaultTimezone,
    boolean publishingEnabled,
    int uploadConcurrency) {

  public boolean configured() {
    return present(clientId) && present(clientSecret) && present(redirectUri) && present(tokenEncryptionKey);
  }

  private static boolean present(String v) {
    return v != null && !v.isBlank();
  }
}
