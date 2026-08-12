package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class PiperProcessRunnerTest {

  @TempDir Path tempDir;
  private PiperProperties properties;
  private Process process;

  @BeforeEach
  void setUp() throws Exception {
    properties = new PiperProperties();
    properties.setExecutable(Files.createFile(tempDir.resolve("piper.exe")));
    properties.setVoiceDirectory(tempDir);
    properties.setTimeout(Duration.ofMillis(25));
    process = Mockito.mock(Process.class);
    when(process.getInputStream()).thenReturn(new ByteArrayInputStream("process error".getBytes()));
    when(process.getOutputStream()).thenReturn(new ByteArrayOutputStream());
  }

  @Test
  void reportsNonZeroPiperExitCodeAndCapturedOutput() throws Exception {
    when(process.waitFor(anyLong(), eq(TimeUnit.MILLISECONDS))).thenReturn(true);
    when(process.exitValue()).thenReturn(7);
    PiperProcessRunner runner = new PiperProcessRunner(properties, builder -> process);

    assertThatThrownBy(
            () ->
                runner.synthesize(
                    "hello",
                    tempDir.resolve("voice.onnx"),
                    tempDir.resolve("voice.onnx.json"),
                    tempDir.resolve("output.wav")))
        .isInstanceOf(TextToSpeechGenerationException.class)
        .hasMessageContaining("code 7")
        .hasMessageContaining("process error");
  }

  @Test
  void terminatesAndReportsAProcessTimeout() throws Exception {
    when(process.waitFor(anyLong(), eq(TimeUnit.MILLISECONDS))).thenReturn(false);
    PiperProcessRunner runner = new PiperProcessRunner(properties, builder -> process);

    assertThatThrownBy(
            () ->
                runner.synthesize(
                    "hello",
                    tempDir.resolve("voice.onnx"),
                    tempDir.resolve("voice.onnx.json"),
                    tempDir.resolve("output.wav")))
        .isInstanceOf(TextToSpeechGenerationException.class)
        .hasMessageContaining("timed out");
    verify(process).destroy();
    verify(process).destroyForcibly();
  }
}
