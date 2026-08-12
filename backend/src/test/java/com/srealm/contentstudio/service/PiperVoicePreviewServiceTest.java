package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class PiperVoicePreviewServiceTest {

  @TempDir Path tempDir;
  private PiperVoiceCatalogService catalog;
  private TtsProperties ttsProperties;

  @BeforeEach
  void setUp() throws Exception {
    PiperProperties properties = new PiperProperties();
    properties.setExecutable(Files.createFile(tempDir.resolve("piper.exe")));
    properties.setVoiceDirectory(tempDir);
    Files.createFile(tempDir.resolve("en_US-amy-medium.onnx"));
    Files.createFile(tempDir.resolve("en_US-amy-medium.onnx.json"));
    catalog = new PiperVoiceCatalogService(properties);
    ttsProperties = new TtsProperties();
    ttsProperties.setWorkingDirectory(tempDir.resolve("work"));
  }

  @Test
  void generatesAndCachesARealPreviewFile() throws Exception {
    PiperProcessRunner runner = Mockito.mock(PiperProcessRunner.class);
    doAnswer(
            invocation -> {
              Files.write(invocation.getArgument(3), new byte[] {1, 2, 3});
              return null;
            })
        .when(runner)
        .synthesize(anyString(), any(Path.class), any(Path.class), any(Path.class));
    PiperVoicePreviewService service = new PiperVoicePreviewService(ttsProperties, catalog, runner);

    Path first = service.generatePreview("piper:en_US-amy-medium");
    FileTime timestamp = Files.getLastModifiedTime(first);
    Path second = service.generatePreview("piper:en_US-amy-medium");

    assertThat(second).isEqualTo(first);
    assertThat(Files.size(second)).isPositive();
    assertThat(Files.getLastModifiedTime(second)).isEqualTo(timestamp);
    verify(runner, times(1))
        .synthesize(
            anyString(), any(Path.class), any(Path.class), any(Path.class));
  }
}
