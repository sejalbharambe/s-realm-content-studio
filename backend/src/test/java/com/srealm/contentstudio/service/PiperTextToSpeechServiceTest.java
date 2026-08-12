package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.service.exception.StoryTextEmptyException;
import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class PiperTextToSpeechServiceTest {

  @TempDir Path tempDir;
  private PiperVoiceCatalogService catalog;
  private TtsProperties ttsProperties;

  @BeforeEach
  void setUp() throws Exception {
    PiperProperties properties = new PiperProperties();
    properties.setExecutable(Files.createFile(tempDir.resolve("piper.exe")));
    properties.setVoiceDirectory(tempDir);
    Files.createFile(tempDir.resolve("en_US-ryan-medium.onnx"));
    Files.createFile(tempDir.resolve("en_US-ryan-medium.onnx.json"));
    catalog = new PiperVoiceCatalogService(properties);
    ttsProperties = new TtsProperties();
    ttsProperties.setWorkingDirectory(tempDir.resolve("work"));
  }

  @Test
  void generatesWavNarrationWithTheSelectedPiperVoice() throws Exception {
    PiperProcessRunner runner = Mockito.mock(PiperProcessRunner.class);
    doAnswer(
            invocation -> {
              Files.write(invocation.getArgument(3), new byte[] {1, 2, 3});
              return null;
            })
        .when(runner)
        .synthesize(anyString(), any(Path.class), any(Path.class), any(Path.class));
    PiperTextToSpeechService service = new PiperTextToSpeechService(ttsProperties, catalog, runner);

    TextToSpeechGenerationResult result =
        service.generateNarration(project("Safe text passed through stdin."), "piper:en_US-ryan-medium");

    assertThat(result.selectedVoice()).isEqualTo("piper:en_US-ryan-medium");
    assertThat(result.audioPath()).hasExtension("wav");
    assertThat(Files.size(result.audioPath())).isPositive();
  }

  @Test
  void propagatesPiperFailureWithoutFallingBack() {
    PiperProcessRunner runner = Mockito.mock(PiperProcessRunner.class);
    Mockito.doThrow(new TextToSpeechGenerationException("Piper exited with code 2"))
        .when(runner)
        .synthesize(anyString(), any(Path.class), any(Path.class), any(Path.class));
    PiperTextToSpeechService service = new PiperTextToSpeechService(ttsProperties, catalog, runner);

    assertThatThrownBy(
            () -> service.generateNarration(project("Narrate this."), "piper:en_US-ryan-medium"))
        .isInstanceOf(TextToSpeechGenerationException.class)
        .hasMessageContaining("Piper exited with code 2");
  }

  @Test
  void rejectsEmptyNarrationText() {
    PiperTextToSpeechService service =
        new PiperTextToSpeechService(ttsProperties, catalog, Mockito.mock(PiperProcessRunner.class));

    assertThatThrownBy(
            () -> service.generateNarration(project("  "), "piper:en_US-ryan-medium"))
        .isInstanceOf(StoryTextEmptyException.class);
  }

  private VideoProject project(String text) {
    VideoProject project = new VideoProject();
    project.setId(42L);
    project.setStoryText(text);
    return project;
  }
}
