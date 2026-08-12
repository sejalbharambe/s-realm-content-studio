package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.PiperVoiceCatalogService.PiperVoice;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PiperTextToSpeechService implements TextToSpeechService {

  private final TtsProperties ttsProperties;
  private final PiperVoiceCatalogService voiceCatalogService;
  private final PiperProcessRunner processRunner;

  public PiperTextToSpeechService(
      TtsProperties ttsProperties,
      PiperVoiceCatalogService voiceCatalogService,
      PiperProcessRunner processRunner) {
    this.ttsProperties = ttsProperties;
    this.voiceCatalogService = voiceCatalogService;
    this.processRunner = processRunner;
  }

  @Override
  public TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice) {
    if (project.getStoryText() == null || project.getStoryText().trim().isBlank()) {
      throw new StoryTextEmptyException("Project story text is empty");
    }

    PiperVoice voice = voiceCatalogService.requireVoice(selectedVoice);
    Path outputPath =
        resolveWorkingDirectory()
            .resolve(
                "project-"
                    + project.getId()
                    + "-piper-"
                    + voice.modelName()
                    + "-"
                    + UUID.randomUUID()
                    + ".wav");
    cleanupQuietly(outputPath);

    try {
      processRunner.synthesize(
          project.getStoryText().trim(),
          voiceCatalogService.modelPath(voice),
          voiceCatalogService.configPath(voice),
          outputPath);
      return TextToSpeechGenerationResult.ready(outputPath, voice.id());
    } catch (RuntimeException exception) {
      cleanupQuietly(outputPath);
      throw exception;
    }
  }

  private Path resolveWorkingDirectory() {
    Path workingDirectory = ttsProperties.getWorkingDirectory();
    if (workingDirectory == null) {
      workingDirectory = Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts");
    }
    try {
      Files.createDirectories(workingDirectory);
      return workingDirectory;
    } catch (IOException exception) {
      throw new TextToSpeechGenerationException("Unable to prepare the Piper working directory", exception);
    }
  }

  private void cleanupQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best-effort cleanup.
    }
  }
}
