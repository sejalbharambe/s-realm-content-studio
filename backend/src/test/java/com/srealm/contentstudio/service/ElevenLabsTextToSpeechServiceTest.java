package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class ElevenLabsTextToSpeechServiceTest {

  @TempDir Path tempDir;

  @Test
  void generatesRealNarrationAudioFromMockedElevenLabsBytes() throws Exception {
    ElevenLabsApiClient apiClient = Mockito.mock(ElevenLabsApiClient.class);
    Path sourceAudio = createMp3File(tempDir.resolve("source.mp3"), 1d);
    when(apiClient.generateSpeech(eq("O4NKp88bb2JkAnrCbwQt"), anyString(), eq("eleven_multilingual_v2"), eq("mp3_44100_128")))
        .thenReturn(Files.readAllBytes(sourceAudio));

    ElevenLabsTextToSpeechService service = createService(apiClient);

    TextToSpeechGenerationResult result =
        service.generateNarration(sampleProject(), "O4NKp88bb2JkAnrCbwQt");

    assertThat(result.state()).isEqualTo(VoiceGenerationState.READY);
    assertThat(result.selectedVoice()).isEqualTo("O4NKp88bb2JkAnrCbwQt");
    assertThat(Files.exists(result.audioPath())).isTrue();
    assertThat(Files.size(result.audioPath())).isPositive();

    AudioMetadata metadata = new AudioMetadataExtractor(new ObjectMapper()).extract(result.audioPath());
    assertThat(metadata.durationSeconds()).isPositive();
    assertThat(metadata.format()).isNotBlank();
  }

  @Test
  void rejectsUnknownVoice() {
    ElevenLabsTextToSpeechService service = createService(Mockito.mock(ElevenLabsApiClient.class));

    assertThatThrownBy(() -> service.generateNarration(sampleProject(), "missing-voice"))
        .isInstanceOf(TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown ElevenLabs voice");
  }

  @Test
  void rejectsEmptyStoryText() {
    ElevenLabsTextToSpeechService service = createService(Mockito.mock(ElevenLabsApiClient.class));
    VideoProject project = sampleProject();
    project.setStoryText("   ");

    assertThatThrownBy(() -> service.generateNarration(project, "O4NKp88bb2JkAnrCbwQt"))
        .isInstanceOf(StoryTextEmptyException.class)
        .hasMessageContaining("empty");
  }

  @Test
  void propagatesElevenLabsUnavailableErrors() {
    ElevenLabsApiClient apiClient = Mockito.mock(ElevenLabsApiClient.class);
    when(apiClient.generateSpeech(eq("O4NKp88bb2JkAnrCbwQt"), anyString(), anyString(), anyString()))
        .thenThrow(new TextToSpeechUnavailableException("ElevenLabs API key is missing or invalid"));

    ElevenLabsTextToSpeechService service = createService(apiClient);

    assertThatThrownBy(() -> service.generateNarration(sampleProject(), "O4NKp88bb2JkAnrCbwQt"))
        .isInstanceOf(TextToSpeechUnavailableException.class)
        .hasMessageContaining("ElevenLabs API key");
  }

  private ElevenLabsTextToSpeechService createService(ElevenLabsApiClient apiClient) {
    ElevenLabsProperties properties = new ElevenLabsProperties();
    properties.setApiKey("test-key");
    properties.setModelId("eleven_multilingual_v2");
    properties.setNarrationOutputFormat("mp3_44100_128");
    properties.setVoices(
        List.of(
            voice("O4NKp88bb2JkAnrCbwQt", "Lauren", "female", "en-US"),
            voice("UzD2XhoJj8J4ncQXotqw", "Quite Authority", null, "en-US"),
            voice("KRzS7KO2TLlh1BRPgHnB", "Dave", "male", "en-US"),
            voice("xbiBdmKZawukYRB1IuEc", "Katie", "female", "en-US"),
            voice("mC104ON19u9NruNfYC3j", "Devan", "male", "en-US")));

    TtsProperties ttsProperties = new TtsProperties();
    ttsProperties.setWorkingDirectory(tempDir);

    return new ElevenLabsTextToSpeechService(
        properties, new ElevenLabsVoiceCatalogService(properties), apiClient, ttsProperties);
  }

  private ElevenLabsProperties.Voice voice(String id, String displayName, String gender, String language) {
    ElevenLabsProperties.Voice voice = new ElevenLabsProperties.Voice();
    voice.setId(id);
    voice.setDisplayName(displayName);
    voice.setGender(gender);
    voice.setLanguage(language);
    return voice;
  }

  private VideoProject sampleProject() {
    VideoProject project = new VideoProject();
    project.setId(1L);
    project.setProjectName("Test project");
    project.setStoryText(
        "A short ElevenLabs narration test. This ensures the API-backed service writes a real MP3 file.");
    return project;
  }

  private Path createMp3File(Path targetPath, double durationSeconds) throws IOException, InterruptedException {
    Process process =
        new ProcessBuilder(
                "ffmpeg",
                "-y",
                "-f",
                "lavfi",
                "-i",
                "sine=frequency=1000:duration=" + durationSeconds,
                "-c:a",
                "libmp3lame",
                targetPath.toAbsolutePath().toString())
            .redirectErrorStream(true)
            .start();
    String output = new String(process.getInputStream().readAllBytes());
    if (!process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS) || process.exitValue() != 0) {
      throw new IllegalStateException("Unable to create test mp3 file: " + output);
    }
    return targetPath;
  }
}
