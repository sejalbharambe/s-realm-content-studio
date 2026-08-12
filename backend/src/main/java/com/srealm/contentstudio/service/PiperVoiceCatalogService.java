package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.TtsVoiceResponse;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import org.springframework.stereotype.Component;

@Component
public class PiperVoiceCatalogService {

  private static final String PROVIDER = TtsProvider.PIPER.name();
  private static final String ID_PREFIX = "piper:";
  private final PiperProperties properties;
  private final Map<String, PiperVoice> voicesById;

  public PiperVoiceCatalogService(PiperProperties properties) {
    this.properties = properties;
    Map<String, PiperVoice> voices = new LinkedHashMap<>();
    add(voices, "en_US-lessac-medium", "Lessac", "female", "medium");
    add(voices, "en_US-ryan-medium", "Ryan", "male", "medium");
    add(voices, "en_US-amy-medium", "Amy", "female", "medium");
    add(voices, "en_US-arctic-medium", "Arctic", null, "medium");
    add(voices, "en_US-hfc_female-medium", "HFC Female", "female", "medium");
    add(voices, "en_US-hfc_male-medium", "HFC Male", "male", "medium");
    add(voices, "en_US-joe-medium", "Joe", "male", "medium");
    add(voices, "en_US-kathleen-low", "Kathleen", "female", "low");
    add(voices, "en_US-kusal-medium", "Kusal", "male", "medium");
    add(voices, "en_US-ljspeech-medium", "LJSpeech", "female", "medium");
    this.voicesById = Collections.unmodifiableMap(new LinkedHashMap<>(voices));
  }

  public List<TtsVoiceResponse> listVoices() {
    return voicesById.values().stream()
        .map(
            voice ->
                new TtsVoiceResponse(
                    voice.id(),
                    voice.displayName(),
                    voice.gender(),
                    "en-US",
                    PROVIDER,
                    voice.quality(),
                    isAvailable(voice)))
        .toList();
  }

  public boolean hasVoice(String voiceId) {
    return voicesById.containsKey(normalize(voiceId));
  }

  public PiperVoice requireVoice(String voiceId) {
    PiperVoice voice = voicesById.get(normalize(voiceId));
    if (voice == null) {
      throw new TtsVoiceNotFoundException("Unknown Piper voice: " + voiceId);
    }
    if (!properties.isConfigured()) {
      throw new TextToSpeechUnavailableException(
          "Piper is not configured. Set PIPER_EXECUTABLE and PIPER_VOICE_DIR");
    }
    if (!Files.isRegularFile(modelPath(voice)) || !Files.isRegularFile(configPath(voice))) {
      throw new TextToSpeechUnavailableException(
          "Piper model or model config is missing for voice: " + voice.displayName());
    }
    return voice;
  }

  public Path modelPath(PiperVoice voice) {
    return properties.getVoiceDirectory().resolve(voice.modelName() + ".onnx");
  }

  public Path configPath(PiperVoice voice) {
    return properties.getVoiceDirectory().resolve(voice.modelName() + ".onnx.json");
  }

  private boolean isAvailable(PiperVoice voice) {
    return properties.isConfigured()
        && Files.isRegularFile(properties.getExecutable())
        && Files.isRegularFile(modelPath(voice))
        && Files.isRegularFile(configPath(voice));
  }

  private void add(
      Map<String, PiperVoice> voices,
      String modelName,
      String displayName,
      String gender,
      String quality) {
    PiperVoice voice =
        new PiperVoice(ID_PREFIX + modelName, modelName, displayName, gender, quality);
    voices.put(voice.id(), voice);
  }

  private String normalize(String voiceId) {
    return voiceId == null ? "" : voiceId.trim();
  }

  public record PiperVoice(
      String id, String modelName, String displayName, String gender, String quality) {}
}
