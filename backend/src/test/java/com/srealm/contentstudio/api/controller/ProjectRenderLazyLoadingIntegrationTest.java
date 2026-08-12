package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectRenderLazyLoadingIntegrationTest {

  private static final Path TEST_ROOT = createTestRoot();
  private static final Path WORK_DIR = TEST_ROOT.resolve("work");
  private static final Path OUTPUT_DIR = TEST_ROOT.resolve("output");

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private NarrationAudioRepository narrationAudioRepository;
  @Autowired private VideoAssetRepository videoAssetRepository;
  @Autowired private VideoProjectBackgroundRepository backgroundRepository;
  @Autowired private GeneratedVideoRepository generatedVideoRepository;

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("app.video-render.ffmpeg-executable", () -> "ffmpeg");
    registry.add("app.video-render.working-directory", () -> WORK_DIR.toString());
    registry.add("app.video-render.output-directory", () -> OUTPUT_DIR.toString());
  }

  @AfterEach
  void cleanData() throws IOException {
    generatedVideoRepository.deleteAllInBatch();
    backgroundRepository.deleteAllInBatch();
    narrationAudioRepository.deleteAllInBatch();
    videoAssetRepository.deleteAllInBatch();
    projectRepository.deleteAllInBatch();
    deleteRecursively(OUTPUT_DIR);
    Files.createDirectories(OUTPUT_DIR);
  }

  @Test
  void rendersWithoutRequiringAnOpenPersistenceContext(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Detached render", "A project that renders outside a transaction.");
    Path narrationFile = createNarrationFile(tempDir.resolve("narration.wav"), 2d);
    Path clipFile = createVideoClip(tempDir.resolve("clip.mp4"), "green", 640, 360, 1d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipFile, 1, 0d, 1d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.projectId").value(project.getId()));

    assertThat(generatedVideoRepository.count()).isEqualTo(1L);
  }

  private VideoProject createProject(String name, String story) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText(story);
    return projectRepository.save(project);
  }

  private NarrationAudio createNarration(VideoProject project, double durationSeconds, Path filePath) {
    NarrationAudio narration = new NarrationAudio();
    narration.setProject(project);
    narration.setFilePath(filePath.toAbsolutePath().toString());
    narration.setDurationSeconds(durationSeconds);
    narration.setFormat("wav");
    narration.setSelectedVoice("female-soft");
    return narrationAudioRepository.save(narration);
  }

  private VideoProjectBackground createBackground(
      VideoProject project, Path clipPath, int sequenceOrder, double startOffsetSeconds, double durationSeconds) {
    VideoAsset asset = new VideoAsset();
    asset.setOriginalFilename(clipPath.getFileName().toString());
    asset.setStoredFilename(clipPath.getFileName().toString());
    asset.setStoredPath(clipPath.toAbsolutePath().toString());
    asset.setFileType("video/mp4");
    asset.setFileSize(sizeOf(clipPath));
    asset.setDurationSeconds(durationSeconds);
    asset.setWidth(1920);
    asset.setHeight(1080);
    asset = videoAssetRepository.save(asset);

    VideoProjectBackground background = new VideoProjectBackground();
    background.setProject(project);
    background.setVideoAsset(asset);
    background.setSequenceOrder(sequenceOrder);
    background.setStartOffsetSeconds(startOffsetSeconds);
    background.setDurationSeconds(durationSeconds);
    return backgroundRepository.save(background);
  }

  private Path createVideoClip(Path targetPath, String color, int width, int height, double durationSeconds)
      throws IOException, InterruptedException {
    runProcess(
        List.of(
            "ffmpeg",
            "-y",
            "-f",
            "lavfi",
            "-i",
            "color=c=" + color + ":s=" + width + "x" + height + ":d=" + durationSeconds + ":r=30",
            "-c:v",
            "libx264",
            "-pix_fmt",
            "yuv420p",
            "-an",
            targetPath.toAbsolutePath().toString()));
    return targetPath;
  }

  private Path createNarrationFile(Path targetPath, double durationSeconds)
      throws IOException, InterruptedException {
    runProcess(
        List.of(
            "ffmpeg",
            "-y",
            "-f",
            "lavfi",
            "-i",
            "sine=frequency=1000:duration=" + durationSeconds,
            "-c:a",
            "pcm_s16le",
            targetPath.toAbsolutePath().toString()));
    return targetPath;
  }

  private String runProcess(List<String> command) throws IOException, InterruptedException {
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
    return output;
  }

  private long sizeOf(Path path) {
    try {
      return Files.size(path);
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to determine file size: " + path, exception);
    }
  }

  private static Path createTestRoot() {
    try {
      Path root = Files.createTempDirectory("content-studio-render-lazy-test-");
      Files.createDirectories(root.resolve("work"));
      Files.createDirectories(root.resolve("output"));
      return root;
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to create the render test root", exception);
    }
  }

  private void deleteRecursively(Path directory) throws IOException {
    if (directory == null || !Files.exists(directory)) {
      return;
    }

    try (var paths = Files.walk(directory)) {
      paths.sorted(Comparator.reverseOrder()).forEach(path -> {
        try {
          Files.deleteIfExists(path);
        } catch (IOException ignored) {
          // Best-effort cleanup.
        }
      });
    }
  }
}
