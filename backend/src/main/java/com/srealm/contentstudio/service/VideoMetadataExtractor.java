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
public class VideoMetadataExtractor {

  private final ObjectMapper objectMapper;

  public VideoMetadataExtractor(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public VideoMetadata extract(Path videoPath) {
    List<String> command = new ArrayList<>();
    command.add("ffprobe");
    command.add("-v");
    command.add("error");
    command.add("-print_format");
    command.add("json");
    command.add("-show_format");
    command.add("-show_streams");
    command.add(videoPath.toAbsolutePath().toString());

    Process process;
    try {
      process = new ProcessBuilder(command).start();
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to start ffprobe for uploaded video", exception);
    }

    CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readStream(process.getInputStream()));
    CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readStream(process.getErrorStream()));

    try {
      boolean finished = process.waitFor(30, TimeUnit.SECONDS);
      if (!finished) {
        process.destroyForcibly();
        throw new VideoAssetProcessingException("ffprobe timed out while inspecting the uploaded video");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new VideoAssetProcessingException("ffprobe was interrupted while inspecting the uploaded video", exception);
    }

    String stdout = stdoutFuture.join();
    String stderr = stderrFuture.join();

    if (process.exitValue() != 0) {
      String message = stderr.isBlank() ? "ffprobe failed to inspect the uploaded video" : stderr.trim();
      throw new VideoAssetProcessingException(message);
    }

    try {
      JsonNode root = objectMapper.readTree(stdout);
      JsonNode format = root.path("format");
      JsonNode streams = root.path("streams");
      JsonNode videoStream = null;
      if (streams.isArray()) {
        for (JsonNode stream : streams) {
          if ("video".equalsIgnoreCase(stream.path("codec_type").asText())) {
            videoStream = stream;
            break;
          }
        }
      }

      Double durationSeconds = format.hasNonNull("duration") ? format.path("duration").asDouble() : null;
      Integer width = videoStream != null && videoStream.hasNonNull("width") ? videoStream.path("width").asInt() : null;
      Integer height =
          videoStream != null && videoStream.hasNonNull("height") ? videoStream.path("height").asInt() : null;

      if (durationSeconds == null || width == null || height == null) {
        throw new VideoAssetProcessingException(
            "ffprobe did not return complete video metadata for the uploaded file");
      }

      return new VideoMetadata(durationSeconds, width, height);
    } catch (IOException exception) {
      throw new VideoAssetProcessingException("Unable to parse ffprobe output for the uploaded video", exception);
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
