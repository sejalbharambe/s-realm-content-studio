package com.srealm.contentstudio.service;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.music-storage")
public class MusicStorageProperties {
  private Path directory;
  public Path getDirectory() { return directory; }
  public void setDirectory(Path directory) { this.directory = directory; }
}
