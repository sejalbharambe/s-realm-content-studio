package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import org.junit.jupiter.api.Test;

class SubtitleFontCatalogServiceTest {
  @Test
  void fallsBackWhenAnAllowedSelectedFontIsUnavailable() {
    SubtitleStyleProperties properties = new SubtitleStyleProperties();
    properties.setFonts(List.of("Definitely Missing Font", "SansSerif"));
    properties.setFallbackFont("SansSerif");
    SubtitleFontCatalogService service = new SubtitleFontCatalogService(properties);
    assertThat(service.resolveForRender("Definitely Missing Font")).isEqualTo("SansSerif");
  }
}
