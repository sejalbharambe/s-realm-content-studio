package com.srealm.contentstudio.service;

import com.srealm.contentstudio.service.PiperVoiceCatalogService.PiperVoice;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class PiperVoicePreviewService implements VoicePreviewService {

  static final String PREVIEW_TEXT =
      "Welcome to S-Realm Content Studio. This is your Piper voice preview.";

  private final TtsProperties ttsProperties;
  private final PiperVoiceCatalogService voiceCatalogService;
  private final PiperProcessRunner processRunner;

  public PiperVoicePreviewService(
      TtsProperties ttsProperties,
      PiperVoiceCatalogService voiceCatalogService,
      PiperProcessRunner processRunner) {
    this.ttsProperties = ttsProperties;
    this.voiceCatalogService = voiceCatalogService;
    this.processRunner = processRunner;
  }

  @Override
  public synchronized Path generatePreview(String voiceId) {
    PiperVoice voice = voiceCatalogService.requireVoice(voiceId);
    Path previewPath = resolvePreviewPath(voice);
    if (isReusable(previewPath)) {
      return previewPath;
    }

    cleanupQuietly(previewPath);
    try {
      processRunner.synthesize(
          PREVIEW_TEXT,
          voiceCatalogService.modelPath(voice),
          voiceCatalogService.configPath(voice),
          previewPath);
      return previewPath;
    } catch (RuntimeException exception) {
      cleanupQuietly(previewPath);
      throw exception;
    }
  }

  Path resolvePreviewPath(PiperVoice voice) {
    return resolvePreviewDirectory()
        .resolve("voice-preview-piper-" + sanitize(voice.modelName()) + ".wav");
  }

  private Path resolvePreviewDirectory() {
    Path baseDirectory = ttsProperties.getWorkingDirectory();
    if (baseDirectory == null) {
      baseDirectory = Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts");
    }
    Path previewDirectory = baseDirectory.resolve("previews");
    try {
      Files.createDirectories(previewDirectory);
      return previewDirectory;
    } catch (IOException exception) {
      throw new TextToSpeechGenerationException("Unable to prepare the Piper preview directory", exception);
    }
  }

  private boolean isReusable(Path previewPath) {
    try {
      return Files.isRegularFile(previewPath) && Files.size(previewPath) > 0;
    } catch (IOException exception) {
      return false;
    }
  }

  private String sanitize(String value) {
    return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
  }

  private void cleanupQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best-effort cleanup.
    }
  }
}
