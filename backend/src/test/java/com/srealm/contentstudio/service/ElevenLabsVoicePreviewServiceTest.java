package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class ElevenLabsVoicePreviewServiceTest {

  @TempDir Path tempDir;

  @Test
  void generatesPreviewAudioAndReusesTheCachedFile() throws Exception {
    ElevenLabsApiClient apiClient = Mockito.mock(ElevenLabsApiClient.class);
    Path sourceAudio = createMp3File(tempDir.resolve("preview-source.mp3"), 1d);
    when(apiClient.generateSpeech(eq("O4NKp88bb2JkAnrCbwQt"), anyString(), eq("eleven_multilingual_v2"), eq("mp3_44100_128")))
        .thenReturn(Files.readAllBytes(sourceAudio));

    ElevenLabsVoicePreviewService service = createService(apiClient);

    Path previewPath = service.generatePreview("O4NKp88bb2JkAnrCbwQt");
    assertThat(Files.exists(previewPath)).isTrue();
    assertThat(Files.size(previewPath)).isPositive();

    FileTime originalLastModifiedTime = Files.getLastModifiedTime(previewPath);
    Thread.sleep(1200L);

    Path cachedPreviewPath = service.generatePreview("O4NKp88bb2JkAnrCbwQt");
    assertThat(cachedPreviewPath).isEqualTo(previewPath);
    assertThat(Files.getLastModifiedTime(cachedPreviewPath)).isEqualTo(originalLastModifiedTime);
  }

  @Test
  void rejectsUnknownVoice() {
    ElevenLabsVoicePreviewService service = createService(Mockito.mock(ElevenLabsApiClient.class));

    assertThatThrownBy(() -> service.generatePreview("missing-voice"))
        .isInstanceOf(com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException.class)
        .hasMessageContaining("Unknown ElevenLabs voice");
  }

  private ElevenLabsVoicePreviewService createService(ElevenLabsApiClient apiClient) {
    ElevenLabsProperties properties = new ElevenLabsProperties();
    properties.setApiKey("test-key");
    properties.setModelId("eleven_multilingual_v2");
    properties.setPreviewText("Welcome to S-Realm Visuals. This is a preview of my storytelling voice.");
    properties.setVoices(
        List.of(
            voice("O4NKp88bb2JkAnrCbwQt", "Lauren", "female", "en-US"),
            voice("UzD2XhoJj8J4ncQXotqw", "Quite Authority", null, "en-US"),
            voice("KRzS7KO2TLlh1BRPgHnB", "Dave", "male", "en-US"),
            voice("xbiBdmKZawukYRB1IuEc", "Katie", "female", "en-US"),
            voice("mC104ON19u9NruNfYC3j", "Devan", "male", "en-US")));

    TtsProperties ttsProperties = new TtsProperties();
    ttsProperties.setWorkingDirectory(tempDir);

    return new ElevenLabsVoicePreviewService(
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
