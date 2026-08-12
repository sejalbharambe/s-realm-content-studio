package com.srealm.contentstudio.service;

import com.srealm.contentstudio.service.exception.VideoRenderException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Component;

@Component
public class FfmpegProcessService {

  private final VideoRenderProperties renderProperties;

  public FfmpegProcessService(VideoRenderProperties renderProperties) {
    this.renderProperties = renderProperties;
  }

  public ProcessResult run(List<String> arguments, Path workingDirectory, Duration timeout, String failureMessage) {
    List<String> command = new ArrayList<>(arguments.size() + 1);
    command.add(renderProperties.getFfmpegExecutable());
    command.addAll(arguments);

    ProcessBuilder builder = new ProcessBuilder(command);
    if (workingDirectory != null) {
      builder.directory(workingDirectory.toFile());
    }

    Process process;
    try {
      process = builder.start();
    } catch (IOException exception) {
      throw new VideoRenderException(failureMessage, exception);
    }

    CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readStream(process.getInputStream()));
    CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readStream(process.getErrorStream()));

    try {
      boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
      if (!finished) {
        process.destroyForcibly();
        throw new VideoRenderException(failureMessage + " (timed out)");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new VideoRenderException(failureMessage, exception);
    }

    String stdout = stdoutFuture.join();
    String stderr = stderrFuture.join();
    int exitCode = process.exitValue();
    return new ProcessResult(exitCode, stdout, stderr);
  }

  public void verifyAvailable() {
    ProcessResult result = run(List.of("-version"), null, Duration.ofSeconds(10), "Unable to start FFmpeg");
    if (result.exitCode() != 0) {
      throw new VideoRenderException(
          result.stderr().isBlank() ? "FFmpeg is not available" : result.stderr().trim());
    }
  }

  private String readStream(InputStream inputStream) {
    try (inputStream; ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
      inputStream.transferTo(outputStream);
      return outputStream.toString(StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to read FFmpeg process output", exception);
    }
  }

  public record ProcessResult(int exitCode, String stdout, String stderr) {}
}
