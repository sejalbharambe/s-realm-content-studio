package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;

class TtsVoiceCatalogServiceTest {

  @Test
  void resolvesLocalPiperAndElevenLabsProviders() {
    TtsVoiceCatalogService catalog = createCatalog();

    assertThat(catalog.resolveProvider("kevin16")).isEqualTo(TtsProvider.LOCAL);
    assertThat(catalog.resolveProvider("piper:en_US-lessac-medium")).isEqualTo(TtsProvider.PIPER);
    assertThat(catalog.resolveProvider("O4NKp88bb2JkAnrCbwQt")).isEqualTo(TtsProvider.ELEVENLABS);
  }

  @Test
  void rejectsUnknownVoice() {
    TtsVoiceCatalogService catalog = createCatalog();

    assertThatThrownBy(() -> catalog.resolveProvider("missing-voice"))
        .isInstanceOf(TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown TTS voice");
  }

  private TtsVoiceCatalogService createCatalog() {
    TtsProperties ttsProperties = new TtsProperties();
    ttsProperties.setProvider("LOCAL");
    ttsProperties.setDefaultVoiceId("kevin16");
    LocalTtsVoiceCatalogService localCatalog = new LocalTtsVoiceCatalogService(ttsProperties);

    ElevenLabsProperties elevenLabsProperties = new ElevenLabsProperties();
    elevenLabsProperties.setVoices(
        List.of(
            voice("O4NKp88bb2JkAnrCbwQt", "Lauren", "female", "en-US"),
            voice("UzD2XhoJj8J4ncQXotqw", "Quite Authority", null, "en-US"),
            voice("KRzS7KO2TLlh1BRPgHnB", "Dave", "male", "en-US"),
            voice("xbiBdmKZawukYRB1IuEc", "Katie", "female", "en-US"),
            voice("mC104ON19u9NruNfYC3j", "Devan", "male", "en-US")));

    return new TtsVoiceCatalogService(
        localCatalog,
        new ElevenLabsVoiceCatalogService(elevenLabsProperties),
        new PiperVoiceCatalogService(new PiperProperties()));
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
