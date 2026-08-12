package com.srealm.contentstudio.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BrandSettingsIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoAssetRepository videoAssetRepository;

  @Test
  void allowsSelectingAndClearingAnOutroAsset(@TempDir Path tempDir) throws Exception {
    VideoAsset asset = createVideoAsset(tempDir.resolve("outro.mp4"));

    mockMvc
        .perform(
            put("/api/brand-settings")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"outroAssetId\":" + asset.getId() + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outroAsset.id").value(asset.getId()));

    mockMvc
        .perform(get("/api/brand-settings"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outroAsset.id").value(asset.getId()));

    mockMvc.perform(delete("/api/brand-settings/outro")).andExpect(status().isOk());

    mockMvc
        .perform(get("/api/brand-settings"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outroAsset").value(org.hamcrest.Matchers.nullValue()));
  }

  @Test
  void returnsNotFoundWhenTheOutroAssetDoesNotExist() throws Exception {
    mockMvc
        .perform(
            put("/api/brand-settings")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"outroAssetId\":999999}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ASSET_NOT_FOUND"));
  }

  private VideoAsset createVideoAsset(Path filePath) throws IOException, InterruptedException {
    runProcess(
        List.of(
            "ffmpeg",
            "-y",
            "-f",
            "lavfi",
            "-i",
            "color=c=black:s=640x360:d=1:r=30",
            "-c:v",
            "libx264",
            "-pix_fmt",
            "yuv420p",
            "-an",
            filePath.toAbsolutePath().toString()));

    VideoAsset asset = new VideoAsset();
    asset.setOriginalFilename(filePath.getFileName().toString());
    asset.setStoredFilename(filePath.getFileName().toString());
    asset.setStoredPath(filePath.toAbsolutePath().toString());
    asset.setFileType("video/mp4");
    asset.setFileSize(Files.size(filePath));
    asset.setDurationSeconds(1d);
    asset.setWidth(640);
    asset.setHeight(360);
    return videoAssetRepository.save(asset);
  }

  private void runProcess(List<String> command) throws IOException, InterruptedException {
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    CompletableFuture<String> outputFuture =
        CompletableFuture.supplyAsync(
            () -> {
              try (InputStream inputStream = process.getInputStream()) {
                return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
              } catch (IOException exception) {
                throw new IllegalStateException(
                    "Unable to read process output: " + String.join(" ", command), exception);
              }
            });

    if (!process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) {
      process.destroyForcibly();
      throw new IllegalStateException("Process timed out: " + String.join(" ", command));
    }
    String output = outputFuture.join();
    if (process.exitValue() != 0) {
      throw new IllegalStateException(
          "Process failed: " + String.join(" ", command) + System.lineSeparator() + output);
    }
  }
}
