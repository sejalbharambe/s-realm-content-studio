package com.srealm.contentstudio.service;

import com.srealm.contentstudio.service.exception.TextToSpeechGenerationException;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class PiperProcessRunner {

  private final PiperProperties properties;
  private final ProcessStarter processStarter;

  @Autowired
  public PiperProcessRunner(PiperProperties properties) {
    this(properties, ProcessBuilder::start);
  }

  PiperProcessRunner(PiperProperties properties, ProcessStarter processStarter) {
    this.properties = properties;
    this.processStarter = processStarter;
  }

  public void synthesize(String text, Path modelPath, Path configPath, Path outputPath) {
    validateConfiguration();
    List<String> command =
        List.of(
            properties.getExecutable().toString(),
            "--model",
            modelPath.toString(),
            "--config",
            configPath.toString(),
            "--output_file",
            outputPath.toString());

    Process process;
    try {
      Files.createDirectories(outputPath.getParent());
      ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
      if (properties.getVoiceDirectory() != null) {
        builder.directory(properties.getVoiceDirectory().toFile());
      }
      process = processStarter.start(builder);
    } catch (IOException exception) {
      throw new TextToSpeechUnavailableException("Unable to start the Piper process", exception);
    }

    CompletableFuture<String> output = readOutput(process.getInputStream());
    try {
      process.getOutputStream().write((text + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
      process.getOutputStream().close();

      Duration timeout = properties.getTimeout() == null ? Duration.ofSeconds(60) : properties.getTimeout();
      if (!process.waitFor(Math.max(1, timeout.toMillis()), TimeUnit.MILLISECONDS)) {
        process.destroy();
        if (!process.waitFor(500, TimeUnit.MILLISECONDS)) {
          process.destroyForcibly();
          process.waitFor(500, TimeUnit.MILLISECONDS);
        }
        throw new TextToSpeechGenerationException(
            "Piper timed out after " + timeout.toMillis() + " ms");
      }

      String processOutput = output.join().trim();
      if (process.exitValue() != 0) {
        throw new TextToSpeechGenerationException(
            "Piper exited with code "
                + process.exitValue()
                + (processOutput.isBlank() ? "" : ": " + abbreviate(processOutput)));
      }
      if (!Files.isRegularFile(outputPath) || Files.size(outputPath) == 0) {
        throw new TextToSpeechGenerationException("Piper did not produce a WAV audio file");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      process.destroyForcibly();
      throw new TextToSpeechGenerationException("Piper synthesis was interrupted", exception);
    } catch (IOException exception) {
      process.destroyForcibly();
      throw new TextToSpeechGenerationException("Unable to communicate with Piper", exception);
    } catch (RuntimeException exception) {
      if (process.isAlive()) {
        process.destroyForcibly();
      }
      throw exception;
    }
  }

  private void validateConfiguration() {
    if (!properties.isConfigured()) {
      throw new TextToSpeechUnavailableException(
          "Piper is not configured. Set PIPER_EXECUTABLE and PIPER_VOICE_DIR");
    }
    if (!Files.isRegularFile(properties.getExecutable())) {
      throw new TextToSpeechUnavailableException(
          "Piper executable was not found: " + properties.getExecutable());
    }
  }

  private CompletableFuture<String> readOutput(InputStream inputStream) {
    return CompletableFuture.supplyAsync(
        () -> {
          try (inputStream) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
          } catch (IOException exception) {
            return "";
          }
        });
  }

  private String abbreviate(String value) {
    return value.length() <= 1000 ? value : value.substring(0, 1000) + "...";
  }

  @FunctionalInterface
  interface ProcessStarter {
    Process start(ProcessBuilder processBuilder) throws IOException;
  }
}
