package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.SubtitleFontResponse;
import com.srealm.contentstudio.service.exception.SubtitleStyleException;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class SubtitleFontCatalogService {
  private final SubtitleStyleProperties properties;
  public SubtitleFontCatalogService(SubtitleStyleProperties properties) { this.properties = properties; }

  public List<SubtitleFontResponse> catalog() {
    Set<String> available = availableFamilies();
    return properties.getFonts().stream().map(name -> new SubtitleFontResponse(name, available.contains(key(name)))).toList();
  }

  public boolean isAllowed(String font) {
    return properties.getFonts().stream().anyMatch(item -> item.equalsIgnoreCase(font));
  }

  public Optional<Path> fontDirectoryForRender() {
    Path directory = properties.getFontDirectory();
    return directory != null && !directory.toString().isBlank() && Files.isDirectory(directory)
        ? Optional.of(directory.toAbsolutePath().normalize()) : Optional.empty();
  }

  public String resolveForRender(String requested) {
    Set<String> available = availableFamilies();
    if (isAllowed(requested) && available.contains(key(requested))) return canonical(requested);
    String fallback = properties.getFallbackFont();
    if (isAllowed(fallback) && available.contains(key(fallback))) return canonical(fallback);
    return properties.getFonts().stream().filter(name -> available.contains(key(name))).findFirst()
        .orElseThrow(() -> new SubtitleStyleException("No configured subtitle font is available on this render machine"));
  }

  private String canonical(String value) {
    return properties.getFonts().stream().filter(name -> name.equalsIgnoreCase(value)).findFirst().orElse(value);
  }

  private Set<String> availableFamilies() {
    Set<String> result = new HashSet<>();
    for (String name : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) result.add(key(name));
    Path directory = properties.getFontDirectory();
    if (directory != null && Files.isDirectory(directory)) {
      try (Stream<Path> files = Files.list(directory)) {
        files.filter(Files::isRegularFile).filter(path -> {
          String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
          return name.endsWith(".ttf") || name.endsWith(".otf");
        }).forEach(path -> {
          try (InputStream input = Files.newInputStream(path)) {
            result.add(key(Font.createFont(Font.TRUETYPE_FONT, input).getFamily()));
          } catch (Exception ignored) { }
        });
      } catch (Exception ignored) { }
    }
    return result;
  }
  private String key(String value) { return value.trim().toLowerCase(Locale.ROOT); }
}
