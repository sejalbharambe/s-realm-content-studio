package com.srealm.contentstudio.service;

import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class ElevenLabsVoicePreviewService {

  private final ElevenLabsProperties elevenLabsProperties;
  private final ElevenLabsVoiceCatalogService voiceCatalogService;
  private final ElevenLabsApiClient elevenLabsApiClient;
  private final TtsProperties ttsProperties;

  public ElevenLabsVoicePreviewService(
      ElevenLabsProperties elevenLabsProperties,
      ElevenLabsVoiceCatalogService voiceCatalogService,
      ElevenLabsApiClient elevenLabsApiClient,
      TtsProperties ttsProperties) {
    this.elevenLabsProperties = elevenLabsProperties;
    this.voiceCatalogService = voiceCatalogService;
    this.elevenLabsApiClient = elevenLabsApiClient;
    this.ttsProperties = ttsProperties;
  }

  public synchronized Path generatePreview(String voiceId) {
    ElevenLabsProperties.Voice voice = voiceCatalogService.requireVoice(voiceId);
    Path previewPath = resolvePreviewPath(voice.getId());
    if (isReusable(previewPath)) {
      return previewPath;
    }

    try {
      Files.createDirectories(previewPath.getParent());
      byte[] audio =
          elevenLabsApiClient.generateSpeech(
              voice.getId(),
              elevenLabsProperties.getPreviewText(),
              elevenLabsProperties.getModelId(),
              elevenLabsProperties.getPreviewOutputFormat());
      if (audio.length == 0) {
        throw new TextToSpeechGenerationException("ElevenLabs returned an empty preview audio response");
      }
      Files.write(previewPath, audio);
      return previewPath;
    } catch (IOException exception) {
      throw new TextToSpeechGenerationException("Unable to persist ElevenLabs voice preview", exception);
    } catch (ElevenLabsApiException exception) {
      throw mapApiException(exception);
    } catch (TextToSpeechUnavailableException exception) {
      throw exception;
    } catch (TextToSpeechGenerationException exception) {
      throw exception;
    }
  }

  Path resolvePreviewPath(String voiceId) {
    Path previewDirectory = resolvePreviewDirectory();
    return previewDirectory.resolve("voice-preview-elevenlabs-" + sanitize(voiceId) + ".mp3");
  }

  private boolean isReusable(Path previewPath) {
    try {
      return Files.exists(previewPath) && Files.size(previewPath) > 0;
    } catch (IOException exception) {
      return false;
    }
  }

  private Path resolvePreviewDirectory() {
    Path baseDirectory =
        ttsProperties.getWorkingDirectory() == null
            ? Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts")
            : ttsProperties.getWorkingDirectory();
    Path previewDirectory = baseDirectory.resolve("previews");
    try {
      Files.createDirectories(previewDirectory);
    } catch (IOException exception) {
      throw new TextToSpeechUnavailableException("Unable to prepare the ElevenLabs preview directory", exception);
    }
    return previewDirectory;
  }

  private String sanitize(String value) {
    if (value == null || value.isBlank()) {
      return "voice";
    }
    return value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
  }

  private RuntimeException mapApiException(ElevenLabsApiException exception) {
    int statusCode = exception.getStatusCode();
    if (statusCode == 401 || statusCode == 403) {
      return new TextToSpeechUnavailableException("ElevenLabs API key is missing or invalid");
    }
    if (statusCode == 402 || statusCode == 429) {
      return new TextToSpeechUnavailableException("ElevenLabs quota is unavailable");
    }
    if (statusCode >= 500) {
      return new TextToSpeechUnavailableException("ElevenLabs service is temporarily unavailable");
    }
    return new TextToSpeechGenerationException(
        "ElevenLabs rejected the preview request: " + exception.getMessage(), exception);
  }
}
