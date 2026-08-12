package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.FfmpegProcessService;
import com.srealm.contentstudio.service.GeneratedVideoService;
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
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectRenderFailureIntegrationTest {

  private static final Path TEST_ROOT = createTestRoot();
  private static final Path WORK_DIR = TEST_ROOT.resolve("work");
  private static final Path OUTPUT_DIR = TEST_ROOT.resolve("output");

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private NarrationAudioRepository narrationAudioRepository;
  @Autowired private VideoAssetRepository videoAssetRepository;
  @Autowired private VideoProjectBackgroundRepository backgroundRepository;
  @Autowired private GeneratedVideoRepository generatedVideoRepository;
  @Autowired private GeneratedVideoService generatedVideoService;

  @MockBean private FfmpegProcessService ffmpegProcessService;

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("app.video-render.ffmpeg-executable", () -> "ffmpeg");
    registry.add("app.video-render.working-directory", () -> WORK_DIR.toString());
    registry.add("app.video-render.output-directory", () -> OUTPUT_DIR.toString());
  }

  @AfterEach
  void cleanOutputDirectory() throws IOException {
    deleteRecursively(OUTPUT_DIR);
    Files.createDirectories(OUTPUT_DIR);
  }

  @Test
  void marksGeneratedVideoAsFailedWhenTheFfmpegProcessFails(@TempDir Path tempDir) throws Exception {
    given(ffmpegProcessService.run(anyList(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyString()))
        .willReturn(new FfmpegProcessService.ProcessResult(1, "", "intentional failure"));

    VideoProject project = createProject("Broken render", "A project that will fail during FFmpeg execution.");
    Path narrationFile = createNarrationFile(tempDir.resolve("narration.wav"), 2d);
    Path clipFile = createVideoClip(tempDir.resolve("clip.mp4"), "green", 640, 360, 1d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipFile, 1, 0d, 1d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("VIDEO_RENDER_FAILED"));

    assertThat(generatedVideoRepository.findAll())
        .singleElement()
        .matches(video -> video.getStatus() == com.srealm.contentstudio.domain.GeneratedVideoStatus.FAILED);
  }

  @Test
  void marksRenderingRecordsFromAnInterruptedBackendRunAsFailed() {
    GeneratedVideo interrupted = new GeneratedVideo();
    interrupted.setProjectId(42L);
    interrupted.setFileName("interrupted.mp4");
    interrupted.setFilePath(OUTPUT_DIR.resolve("interrupted.mp4").toString());
    interrupted.setStatus(GeneratedVideoStatus.RENDERING);
    interrupted = generatedVideoRepository.saveAndFlush(interrupted);

    generatedVideoService.recoverInterruptedRenders();

    assertThat(generatedVideoRepository.findById(interrupted.getId()))
        .get()
        .extracting(GeneratedVideo::getStatus)
        .isEqualTo(GeneratedVideoStatus.FAILED);
  }

  @Test
  void failedAudioApplyKeepsThePreviouslyValidGeneratedVideo(@TempDir Path tempDir) throws Exception {
    given(ffmpegProcessService.run(anyList(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyString()))
        .willReturn(new FfmpegProcessService.ProcessResult(1, "", "intentional remix failure"));
    VideoProject project = createProject("Safe remix", "Keep the old generated video when remixing fails.");
    Path narrationFile = createNarrationFile(tempDir.resolve("safe-narration.wav"), 1d);
    Path clipFile = createVideoClip(tempDir.resolve("safe-video.mp4"), "black", 640, 360, 1d);
    createNarration(project, 1d, narrationFile);
    createBackground(project, clipFile, 1, 0d, 1d);

    GeneratedVideo existing = new GeneratedVideo();
    existing.setProjectId(project.getId());
    existing.setFileName("safe-video.mp4");
    existing.setFilePath(clipFile.toAbsolutePath().toString());
    existing.setDurationSeconds(1d);
    existing.setStatus(GeneratedVideoStatus.COMPLETED);
    existing = generatedVideoRepository.saveAndFlush(existing);

    mockMvc.perform(put("/api/generated-videos/" + existing.getId() + "/audio")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"narrationVolumePercent\":110,\"originalVideoAudioVolumePercent\":25,\"muteOriginalVideoAudio\":false}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("VIDEO_RENDER_FAILED"));

    GeneratedVideo unchanged = generatedVideoRepository.findById(existing.getId()).orElseThrow();
    assertThat(unchanged.getFilePath()).isEqualTo(clipFile.toAbsolutePath().toString());
    assertThat(Files.isRegularFile(clipFile)).isTrue();
    assertThat(unchanged.getNarrationVolumePercent()).isEqualTo(100);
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
      Path root = Files.createTempDirectory("content-studio-render-failure-test-");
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
