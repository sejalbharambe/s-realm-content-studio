package com.srealm.contentstudio.service;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.video-render")
public class VideoRenderProperties {

  private String ffmpegExecutable = "ffmpeg";
  private Path workingDirectory;
  private Path outputDirectory;
  private double musicFadeInSeconds = 1d;
  private double musicFadeOutSeconds = 1.5d;

  public String getFfmpegExecutable() {
    return ffmpegExecutable;
  }

  public void setFfmpegExecutable(String ffmpegExecutable) {
    this.ffmpegExecutable = ffmpegExecutable;
  }

  public Path getWorkingDirectory() {
    return workingDirectory;
  }

  public void setWorkingDirectory(Path workingDirectory) {
    this.workingDirectory = workingDirectory;
  }

  public Path getOutputDirectory() {
    return outputDirectory;
  }

  public void setOutputDirectory(Path outputDirectory) {
    this.outputDirectory = outputDirectory;
  }

  public double getMusicFadeInSeconds() { return musicFadeInSeconds; }
  public void setMusicFadeInSeconds(double value) { this.musicFadeInSeconds = value; }
  public double getMusicFadeOutSeconds() { return musicFadeOutSeconds; }
  public void setMusicFadeOutSeconds(double value) { this.musicFadeOutSeconds = value; }
}
