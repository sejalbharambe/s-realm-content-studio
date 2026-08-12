package com.srealm.contentstudio.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.VideoAssetProcessingException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Component;

@Component
public class AudioMetadataExtractor {

  private final ObjectMapper objectMapper;

  public AudioMetadataExtractor(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public AudioMetadata extract(Path audioPath) {
    List<String> command = new ArrayList<>();
    command.add("ffprobe");
    command.add("-v");
    command.add("error");
    command.add("-print_format");
    command.add("json");
    command.add("-show_format");
    command.add("-show_streams");
    command.add(audioPath.toAbsolutePath().toString());

    Process process;
    try {
      process = new ProcessBuilder(command).start();
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to start ffprobe for narration audio", exception);
    }

    CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readStream(process.getInputStream()));
    CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readStream(process.getErrorStream()));

    try {
      boolean finished = process.waitFor(30, TimeUnit.SECONDS);
      if (!finished) {
        process.destroyForcibly();
        throw new VideoAssetProcessingException("ffprobe timed out while inspecting narration audio");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new VideoAssetProcessingException("ffprobe was interrupted while inspecting narration audio", exception);
    }

    String stdout = stdoutFuture.join();
    String stderr = stderrFuture.join();

    if (process.exitValue() != 0) {
      String message = stderr.isBlank() ? "ffprobe failed to inspect narration audio" : stderr.trim();
      throw new VideoAssetProcessingException(message);
    }

    try {
      JsonNode root = objectMapper.readTree(stdout);
      JsonNode format = root.path("format");

      Double durationSeconds = format.hasNonNull("duration") ? format.path("duration").asDouble() : null;
      String formatName = format.hasNonNull("format_name") ? format.path("format_name").asText() : null;
      if (formatName != null && formatName.contains(",")) {
        formatName = formatName.split(",")[0];
      }

      if (durationSeconds == null || formatName == null || formatName.isBlank()) {
        throw new VideoAssetProcessingException(
            "ffprobe did not return complete audio metadata for the narration file");
      }

      return new AudioMetadata(durationSeconds, formatName);
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to parse ffprobe output for narration audio", exception);
    }
  }

  private String readStream(InputStream inputStream) {
    try (inputStream; ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
      inputStream.transferTo(outputStream);
      return outputStream.toString(StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to read ffprobe output", exception);
    }
  }
}
