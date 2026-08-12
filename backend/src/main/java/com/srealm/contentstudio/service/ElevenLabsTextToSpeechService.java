package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ElevenLabsTextToSpeechService implements TextToSpeechService {

  private final ElevenLabsProperties elevenLabsProperties;
  private final ElevenLabsVoiceCatalogService voiceCatalogService;
  private final ElevenLabsApiClient elevenLabsApiClient;
  private final TtsProperties ttsProperties;

  public ElevenLabsTextToSpeechService(
      ElevenLabsProperties elevenLabsProperties,
      ElevenLabsVoiceCatalogService voiceCatalogService,
      ElevenLabsApiClient elevenLabsApiClient,
      TtsProperties ttsProperties) {
    this.elevenLabsProperties = elevenLabsProperties;
    this.voiceCatalogService = voiceCatalogService;
    this.elevenLabsApiClient = elevenLabsApiClient;
    this.ttsProperties = ttsProperties;
  }

  @Override
  public TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice) {
    if (project.getStoryText() == null || project.getStoryText().trim().isBlank()) {
      throw new StoryTextEmptyException("Project story text is empty");
    }

    ElevenLabsProperties.Voice voice = voiceCatalogService.requireVoice(selectedVoice);
    Path workingDirectory = resolveWorkingDirectory();
    Path outputPath = workingDirectory.resolve(buildFileStem(project.getId(), voice.getId()) + ".mp3");
    cleanupQuietly(outputPath);

    try {
      byte[] audio =
          elevenLabsApiClient.generateSpeech(
              voice.getId(),
              project.getStoryText().trim(),
              elevenLabsProperties.getModelId(),
              elevenLabsProperties.getNarrationOutputFormat());
      if (audio.length == 0) {
        throw new TextToSpeechGenerationException("ElevenLabs returned an empty narration response");
      }
      Files.write(outputPath, audio);
      return TextToSpeechGenerationResult.ready(outputPath, voice.getId());
    } catch (IOException exception) {
      cleanupQuietly(outputPath);
      throw new TextToSpeechGenerationException("Unable to persist ElevenLabs narration audio", exception);
    } catch (TextToSpeechUnavailableException exception) {
      cleanupQuietly(outputPath);
      throw exception;
    } catch (ElevenLabsApiException exception) {
      throw mapApiException(exception);
    } catch (TextToSpeechGenerationException exception) {
      cleanupQuietly(outputPath);
      throw exception;
    } catch (RuntimeException exception) {
      cleanupQuietly(outputPath);
      throw new TextToSpeechGenerationException("Unable to synthesize narration with ElevenLabs", exception);
    }
  }

  private Path resolveWorkingDirectory() {
    Path workingDirectory =
        ttsProperties.getWorkingDirectory() == null
            ? Path.of(System.getProperty("java.io.tmpdir"), "s-realm-content-studio", "tts")
            : ttsProperties.getWorkingDirectory();
    try {
      Files.createDirectories(workingDirectory);
    } catch (IOException exception) {
      throw new TextToSpeechGenerationException("Unable to prepare the ElevenLabs working directory", exception);
    }
    return workingDirectory;
  }

  private String buildFileStem(Long projectId, String voiceId) {
    return "project-" + projectId + "-" + sanitize(voiceId) + "-" + UUID.randomUUID();
  }

  private String sanitize(String value) {
    if (value == null || value.isBlank()) {
      return "voice";
    }
    return value.replaceAll("[^a-zA-Z0-9._-]", "-");
  }

  private void cleanupQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best effort cleanup.
    }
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
        "ElevenLabs rejected the narration request: " + exception.getMessage(), exception);
  }
}
