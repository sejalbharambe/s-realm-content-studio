package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PiperVoiceCatalogServiceTest {

  @TempDir Path tempDir;

  @Test
  void exposesTenFriendlyPiperVoicesWithMetadata() throws Exception {
    PiperProperties properties = configuredProperties();
    createModel("en_US-lessac-medium");
    PiperVoiceCatalogService catalog = new PiperVoiceCatalogService(properties);

    assertThat(catalog.listVoices()).hasSize(10);
    assertThat(catalog.listVoices()).extracting("provider").containsOnly("PIPER");
    assertThat(catalog.listVoices())
        .anySatisfy(
            voice -> {
              assertThat(voice.id()).isEqualTo("piper:en_US-lessac-medium");
              assertThat(voice.displayName()).isEqualTo("Lessac");
              assertThat(voice.language()).isEqualTo("en-US");
              assertThat(voice.quality()).isEqualTo("medium");
              assertThat(voice.previewAvailable()).isTrue();
            });
  }

  @Test
  void rejectsAConfiguredVoiceWhenItsModelIsMissing() throws Exception {
    PiperProperties properties = configuredProperties();
    Files.createFile(tempDir.resolve("piper.exe"));
    PiperVoiceCatalogService catalog = new PiperVoiceCatalogService(properties);

    assertThatThrownBy(() -> catalog.requireVoice("piper:en_US-amy-medium"))
        .isInstanceOf(TextToSpeechUnavailableException.class)
        .hasMessageContaining("model or model config is missing");
  }

  private PiperProperties configuredProperties() {
    PiperProperties properties = new PiperProperties();
    properties.setExecutable(tempDir.resolve("piper.exe"));
    properties.setVoiceDirectory(tempDir);
    return properties;
  }

  private void createModel(String modelName) throws Exception {
    Files.createFile(tempDir.resolve("piper.exe"));
    Files.createFile(tempDir.resolve(modelName + ".onnx"));
    Files.createFile(tempDir.resolve(modelName + ".onnx.json"));
  }
}
