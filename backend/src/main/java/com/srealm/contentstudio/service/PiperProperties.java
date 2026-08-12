package com.srealm.contentstudio.service;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.piper")
public class PiperProperties {

  private Path executable;
  private Path voiceDirectory;
  private Duration timeout = Duration.ofSeconds(60);

  public Path getExecutable() {
    return executable;
  }

  public void setExecutable(Path executable) {
    this.executable = executable;
  }

  public Path getVoiceDirectory() {
    return voiceDirectory;
  }

  public void setVoiceDirectory(Path voiceDirectory) {
    this.voiceDirectory = voiceDirectory;
  }

  public Duration getTimeout() {
    return timeout;
  }

  public void setTimeout(Duration timeout) {
    this.timeout = timeout;
  }

  public boolean isConfigured() {
    return executable != null
        && !executable.toString().isBlank()
        && voiceDirectory != null
        && !voiceDirectory.toString().isBlank();
  }
}
