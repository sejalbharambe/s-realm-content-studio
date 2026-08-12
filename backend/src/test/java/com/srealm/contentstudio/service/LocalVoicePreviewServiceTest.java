package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalVoicePreviewServiceTest {

  @TempDir Path tempDir;

  @Test
  void generatesPreviewAudioAndReusesTheCachedFile() throws Exception {
    LocalVoicePreviewService service = createService("LOCAL");

    Path previewPath = service.generatePreview("kevin16");
    assertThat(Files.exists(previewPath)).isTrue();
    assertThat(Files.size(previewPath)).isPositive();

    AudioMetadata metadata = new AudioMetadataExtractor(new ObjectMapper()).extract(previewPath);
    assertThat(metadata.durationSeconds()).isPositive();
    assertThat(metadata.format()).isNotBlank();

    FileTime originalLastModifiedTime = Files.getLastModifiedTime(previewPath);
    Thread.sleep(1200L);

    Path cachedPreviewPath = service.generatePreview("kevin16");
    assertThat(cachedPreviewPath).isEqualTo(previewPath);
    assertThat(Files.getLastModifiedTime(cachedPreviewPath)).isEqualTo(originalLastModifiedTime);
  }

  @Test
  void rejectsUnknownVoice() {
    LocalVoicePreviewService service = createService("LOCAL");

    assertThatThrownBy(() -> service.generatePreview("missing-voice"))
        .isInstanceOf(TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown local voice");
  }

  private LocalVoicePreviewService createService(String provider) {
    TtsProperties properties = new TtsProperties();
    properties.setProvider(provider);
    properties.setWorkingDirectory(tempDir);
    properties.setDefaultVoiceId("kevin16");
    return new LocalVoicePreviewService(properties, new LocalTtsVoiceCatalogService(properties));
  }
}
