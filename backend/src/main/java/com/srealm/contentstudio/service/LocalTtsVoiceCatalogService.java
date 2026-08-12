package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.TtsVoiceResponse;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.VoiceManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class LocalTtsVoiceCatalogService {

  private static final String PROVIDER = "LOCAL";
  private final TtsProperties ttsProperties;

  public LocalTtsVoiceCatalogService(TtsProperties ttsProperties) {
    this.ttsProperties = ttsProperties;
  }

  public List<TtsVoiceResponse> listVoices() {
    Map<String, TtsVoiceResponse> voices = new LinkedHashMap<>();
    for (Voice voice : VoiceManager.getInstance().getVoices()) {
      voices.putIfAbsent(
          voice.getName(),
          new TtsVoiceResponse(
              voice.getName(),
              buildDisplayName(voice),
              voice.getGender() == null ? null : voice.getGender().toString(),
              toLanguageTag(voice.getLocale()),
              PROVIDER,
              "standard",
              true));
    }
    return new ArrayList<>(voices.values());
  }

  public Voice requireVoice(String voiceId) {
    if (voiceId == null || voiceId.isBlank()) {
      throw new TtsVoiceNotFoundException("A voice must be selected");
    }

    Voice voice = VoiceManager.getInstance().getVoice(voiceId.trim());
    if (voice == null) {
      throw new TtsVoiceNotFoundException("Unknown local voice: " + voiceId);
    }
    return voice;
  }

  public TtsVoiceResponse getDefaultVoice() {
    String defaultVoiceId = ttsProperties.getDefaultVoiceId();
    if (defaultVoiceId == null || defaultVoiceId.isBlank()) {
      return listVoices().stream().findFirst().orElseThrow();
    }
    Voice voice = requireVoice(defaultVoiceId);
    return new TtsVoiceResponse(
        voice.getName(),
        buildDisplayName(voice),
        voice.getGender() == null ? null : voice.getGender().toString(),
        toLanguageTag(voice.getLocale()),
        PROVIDER,
        "standard",
        true);
  }

  public boolean hasVoice(String voiceId) {
    if (voiceId == null || voiceId.isBlank()) {
      return false;
    }
    return VoiceManager.getInstance().getVoice(voiceId.trim()) != null;
  }

  private String buildDisplayName(Voice voice) {
    String description = voice.getDescription();
    if (description == null || description.isBlank()) {
      return capitalizeVoiceName(voice.getName());
    }
    return capitalizeVoiceName(voice.getName()) + " - " + description;
  }

  private String capitalizeVoiceName(String voiceName) {
    if (voiceName == null || voiceName.isBlank()) {
      return "Unknown voice";
    }
    String[] parts = voiceName.split("\\s+");
    StringBuilder builder = new StringBuilder();
    for (String part : parts) {
      if (builder.length() > 0) {
        builder.append(' ');
      }
      builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
    }
    return builder.toString();
  }

  private String toLanguageTag(Locale locale) {
    return locale == null ? null : locale.toLanguageTag();
  }
}
