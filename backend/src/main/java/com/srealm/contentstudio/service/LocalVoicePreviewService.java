package com.srealm.contentstudio.service;

import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.audio.SingleFileAudioPlayer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.sound.sampled.AudioFileFormat;
import org.springframework.stereotype.Service;

@Service
public class LocalVoicePreviewService implements VoicePreviewService {

  private static final String PREVIEW_TEXT =
      "Welcome to S-Realm Content Studio. This is a preview of this voice.";

  private final TtsProperties ttsProperties;
  private final LocalTtsVoiceCatalogService voiceCatalogService;

  public LocalVoicePreviewService(
      TtsProperties ttsProperties, LocalTtsVoiceCatalogService voiceCatalogService) {
    this.ttsProperties = ttsProperties;
    this.voiceCatalogService = voiceCatalogService;
  }

  public synchronized Path generatePreview(String voiceId) {
    Voice voice;
    try {
      voice = voiceCatalogService.requireVoice(voiceId);
    } catch (TtsVoiceNotFoundException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new TextToSpeechGenerationException("Local TTS voices are not available", exception);
    }

    Path previewPath = resolvePreviewPath(voice.getName());
    if (isReusable(previewPath)) {
      return previewPath;
    }

    Path outputBase = Path.of(previewPath.toString().substring(0, previewPath.toString().length() - 4));
    cleanupQuietly(previewPath);

    SingleFileAudioPlayer player = new SingleFileAudioPlayer(outputBase.toString(), AudioFileFormat.Type.WAVE);
    try {
      Files.createDirectories(previewPath.getParent());
      voice.allocate();
      voice.setAudioPlayer(player);
      voice.speak(PREVIEW_TEXT);
      return previewPath;
    } catch (Exception exception) {
      cleanupQuietly(previewPath);
      throw new TextToSpeechGenerationException("Unable to synthesize voice preview locally", exception);
    } finally {
      try {
        player.close();
      } catch (Exception ignored) {
        // Best-effort cleanup.
      }
      try {
        voice.deallocate();
      } catch (Exception ignored) {
        // Best-effort cleanup.
      }
    }
  }

  Path resolvePreviewPath(String voiceName) {
    Path previewDirectory = resolvePreviewDirectory();
    return previewDirectory.resolve("voice-preview-" + sanitize(voiceName) + ".wav");
  }

  private boolean isReusable(Path previewPath) {
    try {
      return Files.exists(previewPath) && Files.size(previewPath) > 0;
    } catch (IOException exception) {
      return false;
    }
  }

  private Path resolvePreviewDirectory() {
    Path workingDirectory = ttsProperties.getWorkingDirectory();
    if (workingDirectory == null) {
      workingDirectory = Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts");
    }

    Path previewDirectory = workingDirectory.resolve("previews");
    try {
      Files.createDirectories(previewDirectory);
    } catch (IOException exception) {
      throw new TextToSpeechUnavailableException("Unable to prepare the voice preview directory", exception);
    }
    return previewDirectory;
  }

  private String sanitize(String voiceName) {
    if (voiceName == null || voiceName.isBlank()) {
      return "voice";
    }
    return voiceName.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
  }

  private void cleanupQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best-effort cleanup.
    }
  }
}
