package com.srealm.contentstudio.service;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.tts")
public class TtsProperties {

  private String provider;
  private String defaultVoiceId;
  private Path workingDirectory;

  public String getProvider() {
    return provider;
  }

  public void setProvider(String provider) {
    this.provider = provider;
  }

  public String getDefaultVoiceId() {
    return defaultVoiceId;
  }

  public void setDefaultVoiceId(String defaultVoiceId) {
    this.defaultVoiceId = defaultVoiceId;
  }

  public Path getWorkingDirectory() {
    return workingDirectory;
  }

  public void setWorkingDirectory(Path workingDirectory) {
    this.workingDirectory = workingDirectory;
  }

  public boolean isConfigured() {
    return provider != null && !provider.isBlank();
  }

  public boolean isLocalProvider() {
    return true;
  }
}
