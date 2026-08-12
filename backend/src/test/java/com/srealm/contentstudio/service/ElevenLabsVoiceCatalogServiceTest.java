package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ElevenLabsVoiceCatalogServiceTest {

  @Test
  void listsConfiguredElevenLabsVoices() {
    ElevenLabsVoiceCatalogService catalog = createCatalog();

    assertThat(catalog.listVoices())
        .extracting("provider")
        .containsOnly(TtsProvider.ELEVENLABS.name());
    assertThat(catalog.listVoices()).hasSize(5);
    assertThat(catalog.listVoices()).anySatisfy(voice -> assertThat(voice.previewAvailable()).isTrue());
  }

  @Test
  void rejectsUnknownVoice() {
    ElevenLabsVoiceCatalogService catalog = createCatalog();

    assertThatThrownBy(() -> catalog.requireVoice("missing-voice"))
        .isInstanceOf(TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown ElevenLabs voice");
  }

  private ElevenLabsVoiceCatalogService createCatalog() {
    ElevenLabsProperties properties = new ElevenLabsProperties();
    properties.setApiKey("test-key");
    properties.setVoices(
        List.of(
            voice("O4NKp88bb2JkAnrCbwQt", "Lauren", "female", "en-US"),
            voice("UzD2XhoJj8J4ncQXotqw", "Quite Authority", null, "en-US"),
            voice("KRzS7KO2TLlh1BRPgHnB", "Dave", "male", "en-US"),
            voice("xbiBdmKZawukYRB1IuEc", "Katie", "female", "en-US"),
            voice("mC104ON19u9NruNfYC3j", "Devan", "male", "en-US")));
    return new ElevenLabsVoiceCatalogService(properties);
  }

  private ElevenLabsProperties.Voice voice(String id, String displayName, String gender, String language) {
    ElevenLabsProperties.Voice voice = new ElevenLabsProperties.Voice();
    voice.setId(id);
    voice.setDisplayName(displayName);
    voice.setGender(gender);
    voice.setLanguage(language);
    return voice;
  }
}
