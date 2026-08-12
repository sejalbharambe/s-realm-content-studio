package com.srealm.contentstudio.service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.subtitle-style")
public class SubtitleStyleProperties {
  private Path fontDirectory;
  private String fallbackFont = "Arial";
  private List<String> fonts = new ArrayList<>(List.of("Arial", "Verdana", "Georgia", "Times New Roman", "Trebuchet MS", "Segoe UI", "Courier New"));
  public Path getFontDirectory() { return fontDirectory; }
  public void setFontDirectory(Path value) { fontDirectory = value; }
  public String getFallbackFont() { return fallbackFont; }
  public void setFallbackFont(String value) { fallbackFont = value; }
  public List<String> getFonts() { return fonts; }
  public void setFonts(List<String> value) { fonts = value; }
}
