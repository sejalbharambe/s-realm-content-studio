package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.TtsVoiceResponse;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import org.springframework.stereotype.Component;

@Component
public class ElevenLabsVoiceCatalogService {

  private static final String PROVIDER = TtsProvider.ELEVENLABS.name();
  private final Map<String, ElevenLabsProperties.Voice> voicesById;

  public ElevenLabsVoiceCatalogService(ElevenLabsProperties elevenLabsProperties) {
    Map<String, ElevenLabsProperties.Voice> voices = new LinkedHashMap<>();
    List<ElevenLabsProperties.Voice> configuredVoices = elevenLabsProperties.getVoices();
    List<ElevenLabsProperties.Voice> sourceVoices =
        configuredVoices == null || configuredVoices.isEmpty() ? defaultVoices() : configuredVoices;
    for (ElevenLabsProperties.Voice voice : sourceVoices) {
      if (voice.getId() != null && !voice.getId().isBlank()) {
        voices.put(voice.getId(), voice);
      }
    }
    this.voicesById = Collections.unmodifiableMap(new LinkedHashMap<>(voices));
  }

  public List<TtsVoiceResponse> listVoices() {
    return voicesById.values().stream()
        .map(
            voice ->
                new TtsVoiceResponse(
                    voice.getId(),
                    displayName(voice),
                    normalizeNullable(voice.getGender()),
                    normalizeNullable(voice.getLanguage()),
                    PROVIDER,
                    "premium",
                    true))
        .toList();
  }

  public ElevenLabsProperties.Voice requireVoice(String voiceId) {
    ElevenLabsProperties.Voice voice = voicesById.get(normalize(voiceId));
    if (voice == null) {
      throw new TtsVoiceNotFoundException("Unknown ElevenLabs voice: " + voiceId);
    }
    return voice;
  }

  public boolean hasVoice(String voiceId) {
    return voicesById.containsKey(normalize(voiceId));
  }

  private String displayName(ElevenLabsProperties.Voice voice) {
    String displayName = voice.getDisplayName();
    if (displayName == null || displayName.isBlank()) {
      return voice.getId();
    }
    return displayName;
  }

  private String normalizeNullable(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }

  private List<ElevenLabsProperties.Voice> defaultVoices() {
    return List.of(
        voice("O4NKp88bb2JkAnrCbwQt", "Lauren", "female", "en-US"),
        voice("UzD2XhoJj8J4ncQXotqw", "Quite Authority", null, "en-US"),
        voice("KRzS7KO2TLlh1BRPgHnB", "Dave", "male", "en-US"),
        voice("xbiBdmKZawukYRB1IuEc", "Katie", "female", "en-US"),
        voice("mC104ON19u9NruNfYC3j", "Devan", "male", "en-US"));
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
