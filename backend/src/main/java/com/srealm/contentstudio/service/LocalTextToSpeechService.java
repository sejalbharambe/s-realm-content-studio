package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.audio.SingleFileAudioPlayer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.sound.sampled.AudioFileFormat;
import org.springframework.stereotype.Service;

@Service
public class LocalTextToSpeechService implements TextToSpeechService {

  private final TtsProperties ttsProperties;
  private final LocalTtsVoiceCatalogService voiceCatalogService;

  public LocalTextToSpeechService(
      TtsProperties ttsProperties, LocalTtsVoiceCatalogService voiceCatalogService) {
    this.ttsProperties = ttsProperties;
    this.voiceCatalogService = voiceCatalogService;
  }

  @Override
  public TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice) {
    if (project.getStoryText() == null || project.getStoryText().trim().isBlank()) {
      throw new StoryTextEmptyException("Project story text is empty");
    }

    Voice voice;
    try {
      voice = voiceCatalogService.requireVoice(selectedVoice);
    } catch (TtsVoiceNotFoundException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new TextToSpeechUnavailableException("Local TTS voices are not available", exception);
    }

    Path workingDirectory = resolveWorkingDirectory();
    Path outputBase = workingDirectory.resolve(buildFileStem(project.getId(), selectedVoice));
    Path wavPath = Path.of(outputBase.toString() + ".wav");
    cleanupQuietly(wavPath);

    SingleFileAudioPlayer player = new SingleFileAudioPlayer(outputBase.toString(), AudioFileFormat.Type.WAVE);
    try {
      voice.allocate();
      voice.setAudioPlayer(player);
      voice.speak(project.getStoryText().trim());
      return TextToSpeechGenerationResult.ready(wavPath, voice.getName());
    } catch (Exception exception) {
      cleanupQuietly(wavPath);
      throw new TextToSpeechGenerationException("Unable to synthesize narration locally", exception);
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

  private Path resolveWorkingDirectory() {
    Path workingDirectory = ttsProperties.getWorkingDirectory();
    if (workingDirectory == null) {
      workingDirectory = Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts");
    }
    try {
      Files.createDirectories(workingDirectory);
    } catch (IOException exception) {
      throw new TextToSpeechUnavailableException(
          "Unable to prepare the local TTS working directory", exception);
    }
    return workingDirectory;
  }

  private String buildFileStem(Long projectId, String selectedVoice) {
    String voice = selectedVoice == null ? "voice" : selectedVoice.replaceAll("[^a-zA-Z0-9._-]", "-");
    return "project-" + projectId + "-" + voice + "-" + UUID.randomUUID();
  }

  private void cleanupQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best-effort cleanup.
    }
  }
}
