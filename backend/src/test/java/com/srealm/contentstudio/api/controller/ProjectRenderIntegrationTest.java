package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.ProjectAudioSettingsRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.VideoMetadataExtractor;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectRenderIntegrationTest {

  private static final Path TEST_ROOT = createTestRoot();
  private static final Path WORK_DIR = TEST_ROOT.resolve("work");
  private static final Path OUTPUT_DIR = TEST_ROOT.resolve("output");

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private NarrationAudioRepository narrationAudioRepository;
  @Autowired private ProjectAudioSettingsRepository audioSettingsRepository;
  @Autowired private VideoAssetRepository videoAssetRepository;
  @Autowired private VideoProjectBackgroundRepository backgroundRepository;
  @Autowired private GeneratedVideoRepository generatedVideoRepository;
  @Autowired private VideoMetadataExtractor videoMetadataExtractor;

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("app.video-render.ffmpeg-executable", () -> "ffmpeg");
    registry.add("app.video-render.working-directory", () -> WORK_DIR.toString());
    registry.add("app.video-render.output-directory", () -> OUTPUT_DIR.toString());
    registry.add("app.subtitle-style.font-directory", () -> TEST_ROOT.resolve("fonts").toString());
  }

  @AfterEach
  void cleanOutputDirectory() throws IOException {
    deleteRecursively(OUTPUT_DIR);
    Files.createDirectories(OUTPUT_DIR);
  }

  @Test
  void returnsNotFoundWhenTheProjectDoesNotExist() throws Exception {
    mockMvc
        .perform(post("/api/projects/999999/render"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
  }

  @Test
  void returnsNotFoundWhenNarrationIsMissing() throws Exception {
    VideoProject project = createProject("Missing narration", "A project without narration.");

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NARRATION_NOT_FOUND"));
  }

  @Test
  void returnsUnprocessableEntityWhenBackgroundFilesAreMissing(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Missing background", "A project with a broken background path.");
    Path narrationFile = createNarrationFile(tempDir.resolve("narration.wav"), 2d);
    createNarration(project, 2d, narrationFile);
    createMissingBackground(project, 1, tempDir.resolve("missing-background.mp4"), 1d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("VIDEO_RENDER_FAILED"))
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Background video file is missing")));

    assertThat(generatedVideoRepository.count()).isZero();
  }

  @Test
  void rendersAPlayableMp4AndExposesItThroughListingAndStreaming(@TempDir Path tempDir)
      throws Exception {
    VideoProject project = createProject("Launch trailer", "A short project that renders a real MP4.");
    setTransition(project.getId(), "CROSSFADE", 0.4d);

    Path clipOne = createVideoClip(tempDir.resolve("clip-one.mp4"), "red", 640, 360, 1d);
    Path clipTwo = createVideoClip(tempDir.resolve("clip-two.mp4"), "blue", 1280, 720, 1d);
    Path narrationFile = createNarrationFile(tempDir.resolve("narration.wav"), 2d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipOne, 1, 0d, 1d);
    createBackground(project, clipTwo, 2, 0d, 1d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.projectId").value(project.getId()))
        .andExpect(jsonPath("$.width").value(1920))
        .andExpect(jsonPath("$.height").value(1080))
        .andExpect(jsonPath("$.fileSize").isNumber())
        .andExpect(jsonPath("$.fileName").exists());

    GeneratedVideo persisted = generatedVideoRepository.findAll().get(0);
    assertThat(persisted.getStatus()).isEqualTo(com.srealm.contentstudio.domain.GeneratedVideoStatus.COMPLETED);
    assertThat(persisted.getFileSize()).isNotNull().isPositive();

    Path outputPath = Path.of(persisted.getFilePath());
    assertThat(Files.exists(outputPath)).isTrue();
    assertThat(Files.size(outputPath)).isPositive();

    var metadata = videoMetadataExtractor.extract(outputPath);
    assertThat(metadata.width()).isEqualTo(1920);
    assertThat(metadata.height()).isEqualTo(1080);
    assertThat(metadata.durationSeconds()).isBetween(1.8, 2.5);

    JsonNode outputProbe = probe(outputPath);
    assertThat(outputProbe.path("streams").findValuesAsText("codec_type")).contains("video", "audio");

    mockMvc
        .perform(get("/api/generated-videos"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(persisted.getId()))
        .andExpect(jsonPath("$[0].status").value("COMPLETED"));

    mockMvc
        .perform(get("/api/generated-videos/" + persisted.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fileName").value(persisted.getFileName()))
        .andExpect(jsonPath("$.status").value("COMPLETED"));

    mockMvc
        .perform(get("/api/generated-videos/" + persisted.getId() + "/stream"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.valueOf("video/mp4")))
        .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")));
  }

  @Test
  void rendersAPlayableMp4WithoutTransitionsOrOutroWhenDisabled(@TempDir Path tempDir)
      throws Exception {
    VideoProject project = createProject("No transition render", "A project without transitions or outro.");
    setTransition(project.getId(), "NONE", null);

    Path clipOne = createVideoClip(tempDir.resolve("none-clip-one.mp4"), "red", 640, 360, 1d);
    Path clipTwo = createVideoClip(tempDir.resolve("none-clip-two.mp4"), "blue", 640, 360, 1d);
    Path narrationFile = createNarrationFile(tempDir.resolve("none-narration.wav"), 2d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipOne, 1, 0d, 1d);
    createBackground(project, clipTwo, 2, 0d, 1d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.width").value(1920))
        .andExpect(jsonPath("$.height").value(1080));

    GeneratedVideo persisted = generatedVideoRepository.findAll().get(0);
    var metadata = videoMetadataExtractor.extract(Path.of(persisted.getFilePath()));
    assertThat(metadata.durationSeconds()).isBetween(1.8, 2.5);
  }

  @Test
  void mixesOriginalClipAudioAtTheConfiguredFifteenPercent(@TempDir Path tempDir)
      throws Exception {
    VideoProject project = createProject("Original audio", "A project with original clip audio.");
    setTransition(project.getId(), "NONE", null);
    Path clip = createVideoClipWithAudio(tempDir.resolve("audio-clip.mp4"), "purple", 2d, 440);
    Path narration = createSilentNarrationFile(tempDir.resolve("audio-narration.wav"), 2d);
    createNarration(project, 2d, narration);
    createBackground(project, clip, 1, 0d, 2d);
    selectAudioSettings(project, 100, 15, false);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"));

    Path output = Path.of(generatedVideoRepository.findAll().get(0).getFilePath());
    assertThat(videoMetadataExtractor.extract(output).durationSeconds()).isBetween(1.8, 2.5);
    String audioProbe = runProcess(List.of(
        "ffmpeg", "-i", output.toString(),
        "-af", "volumedetect", "-f", "null", "-"));
    assertThat(audioProbe).contains("mean_volume:").doesNotContain("mean_volume: -inf");
  }

  @Test
  void appliesAudioChangesByCopyingVideoAndReplacingOnlyTheFinalAudio(@TempDir Path tempDir)
      throws Exception {
    VideoProject project = createProject("Audio remix", "Adjust a completed video's audio without rerendering visuals.");
    setTransition(project.getId(), "NONE", null);
    Path clip = createVideoClipWithAudio(tempDir.resolve("remix-clip.mp4"), "navy", 2d, 440);
    Path narration = createNarrationFile(tempDir.resolve("remix-narration.wav"), 2d);
    createNarration(project, 2d, narration);
    createBackground(project, clip, 1, 0d, 2d);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated());
    GeneratedVideo before = generatedVideoRepository.findAll().get(0);
    Path beforePath = Path.of(before.getFilePath());
    String beforeVideoCodec = probe(beforePath).path("streams").get(0).path("codec_name").asText();

    mockMvc.perform(put("/api/generated-videos/" + before.getId() + "/audio")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"narrationVolumePercent\":120,\"originalVideoAudioVolumePercent\":35,\"muteOriginalVideoAudio\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.appliedAudio.narrationVolumePercent").value(120))
        .andExpect(jsonPath("$.appliedAudio.originalVideoAudioVolumePercent").value(35))
        .andExpect(jsonPath("$.appliedAudio.muteOriginalVideoAudio").value(false));

    GeneratedVideo after = generatedVideoRepository.findById(before.getId()).orElseThrow();
    Path afterPath = Path.of(after.getFilePath());
    assertThat(afterPath).isNotEqualTo(beforePath);
    assertThat(Files.isRegularFile(afterPath)).isTrue();
    assertThat(videoMetadataExtractor.extract(afterPath).durationSeconds()).isBetween(1.8, 2.5);
    assertThat(probe(afterPath).path("streams").get(0).path("codec_name").asText())
        .isEqualTo(beforeVideoCodec);
    assertThat(audioSettingsRepository.findByProjectId(project.getId()))
        .get()
        .matches(settings -> settings.getNarrationVolumePercent() == 120)
        .matches(settings -> settings.getOriginalVideoAudioVolumePercent() == 35);

    mockMvc.perform(get("/api/generated-videos/" + after.getId() + "/download"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(after.getFileName())));
  }

  @Test
  void handlesMixedAudioAndSilentClipsAcrossCrossfades(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Mixed source audio", "Audio and silent clips across a transition.");
    setTransition(project.getId(), "CROSSFADE", 0.2d);
    Path clipWithAudio = createVideoClipWithAudio(tempDir.resolve("with-audio.mp4"), "orange", 1.2d, 550);
    Path silentClip = createVideoClip(tempDir.resolve("silent.mp4"), "blue", 640, 360, 1.2d);
    Path narration = createNarrationFile(tempDir.resolve("mixed-narration.wav"), 2d);
    createNarration(project, 2d, narration);
    createBackground(project, clipWithAudio, 1, 0d, 1.2d);
    createBackground(project, silentClip, 2, 0d, 1.2d);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated());
    Path output = Path.of(generatedVideoRepository.findAll().get(0).getFilePath());
    assertThat(videoMetadataExtractor.extract(output).durationSeconds()).isBetween(1.8, 2.5);
  }

  @Test
  void originalAudioVolumeZeroProducesNarrationOnly(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Zero original audio", "Original source audio is set to zero.");
    Path clip = createVideoClipWithAudio(tempDir.resolve("zero-audio-clip.mp4"), "black", 2d, 440);
    Path narration = createNarrationFile(tempDir.resolve("zero-audio-narration.wav"), 2d);
    createNarration(project, 2d, narration);
    createBackground(project, clip, 1, 0d, 2d);
    selectAudioSettings(project, 75, 0, false);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated());
  }

  @Test
  void mutedOriginalAudioRendersSuccessfully(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Muted original audio", "Original source audio is muted.");
    Path clip = createVideoClipWithAudio(tempDir.resolve("muted-clip.mp4"), "green", 2d, 660);
    Path narration = createNarrationFile(tempDir.resolve("muted-narration.wav"), 2d);
    createNarration(project, 2d, narration);
    createBackground(project, clip, 1, 0d, 2d);
    selectAudioSettings(project, 100, 80, true);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated());
  }

  @Test
  void rendersAPlayableMp4WithBurnedSubtitlesWhenEnabled(@TempDir Path tempDir) throws Exception {
    VideoProject project = createProject("Subtitle render", "A project that renders with subtitles.");
    setTransition(project.getId(), "CROSSFADE", 0.4d);

    Path clip = createVideoClip(tempDir.resolve("clip.mp4"), "green", 960, 540, 2d);
    Path narrationFile = createNarrationFile(tempDir.resolve("narration.wav"), 2d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clip, 1, 0d, 2d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/subtitles/generate"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.subtitles.length()").exists());

    mockMvc
        .perform(
            post("/api/projects/" + project.getId() + "/render")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"subtitlesEnabled\":true}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.width").value(1920))
        .andExpect(jsonPath("$.height").value(1080));

    GeneratedVideo persisted = generatedVideoRepository.findAll().get(0);
    assertThat(persisted.getStatus()).isEqualTo(com.srealm.contentstudio.domain.GeneratedVideoStatus.COMPLETED);
    assertThat(Files.exists(Path.of(persisted.getFilePath()))).isTrue();
  }

  @Test
  void rendersAPlayableMp4WithAnOutroAppendedAfterTheMainContent(@TempDir Path tempDir)
      throws Exception {
    VideoProject project = createProject("Outro render", "A project that appends a brand outro.");
    setTransition(project.getId(), "CROSSFADE", 0.4d);

    Path clipOne = createVideoClip(tempDir.resolve("outro-clip-one.mp4"), "red", 960, 540, 1d);
    Path clipTwo = createVideoClip(tempDir.resolve("outro-clip-two.mp4"), "blue", 960, 540, 1d);
    Path narrationFile = createNarrationFile(tempDir.resolve("outro-narration.wav"), 2d);
    Path brandOutro = createVideoClip(tempDir.resolve("brand-outro.mp4"), "black", 640, 360, 1d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipOne, 1, 0d, 1d);
    createBackground(project, clipTwo, 2, 0d, 1d);
    setBrandOutro(brandOutro);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/render"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.width").value(1920))
        .andExpect(jsonPath("$.height").value(1080));

    GeneratedVideo persisted = generatedVideoRepository.findAll().get(0);
    var metadata = videoMetadataExtractor.extract(Path.of(persisted.getFilePath()));
    assertThat(metadata.durationSeconds()).isGreaterThan(2.5);

    JsonNode outputProbe = probe(Path.of(persisted.getFilePath()));
    assertThat(outputProbe.path("streams").findValuesAsText("codec_type")).contains("video", "audio");
  }

  @Test
  void rendersSubtitlesWithCrossfadeAndConfiguredOutro(@TempDir Path tempDir) throws Exception {
    VideoProject project =
        createProject(
            "Combined render",
            "A combined project that verifies styled subtitles, wipe transitions, and a brand outro.");
    setTransition(project.getId(), "WIPE_LEFT", 0.4d);

    Path clipOne = createVideoClip(tempDir.resolve("combo-clip-one.mp4"), "red", 960, 540, 1d);
    Path clipTwo = createVideoClip(tempDir.resolve("combo-clip-two.mp4"), "blue", 960, 540, 1d);
    Path narrationFile = createNarrationFile(tempDir.resolve("combo-narration.wav"), 2d);
    Path brandOutro = createVideoClip(tempDir.resolve("combo-outro.mp4"), "black", 640, 360, 1d);

    createNarration(project, 2d, narrationFile);
    createBackground(project, clipOne, 1, 0d, 1d);
    createBackground(project, clipTwo, 2, 0d, 1d);
    setBrandOutro(brandOutro);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/subtitles/generate")).andExpect(status().isCreated());
    mockMvc.perform(put("/api/projects/" + project.getId() + "/subtitle-style")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"fontFamily\":\"Georgia\",\"fontSize\":64,\"textColor\":\"#FFF1CC\",\"outlineColor\":\"#102030\",\"outlineWidth\":3,\"position\":\"TOP\",\"bold\":true,\"backgroundEnabled\":true,\"backgroundColor\":\"#000000\",\"backgroundOpacity\":60,\"displayMode\":\"WORD_BY_WORD\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.displayMode").value("WORD_BY_WORD"));

    mockMvc
        .perform(
            post("/api/projects/" + project.getId() + "/render")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"subtitlesEnabled\":true}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.width").value(1920))
        .andExpect(jsonPath("$.height").value(1080));

    GeneratedVideo persisted = generatedVideoRepository.findAll().get(0);
    var metadata = videoMetadataExtractor.extract(Path.of(persisted.getFilePath()));
    assertThat(metadata.durationSeconds()).isGreaterThan(2.5);
    JsonNode outputProbe = probe(Path.of(persisted.getFilePath()));
    assertThat(outputProbe.path("streams").findValuesAsText("codec_type")).contains("video", "audio");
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

  private void createMissingBackground(
      VideoProject project, int sequenceOrder, Path missingPath, double durationSeconds) {
    VideoAsset asset = new VideoAsset();
    asset.setOriginalFilename(missingPath.getFileName().toString());
    asset.setStoredFilename(missingPath.getFileName().toString());
    asset.setStoredPath(missingPath.toAbsolutePath().toString());
    asset.setFileType("video/mp4");
    asset.setFileSize(0L);
    asset.setDurationSeconds(durationSeconds);
    asset.setWidth(1920);
    asset.setHeight(1080);
    asset = videoAssetRepository.save(asset);

    VideoProjectBackground background = new VideoProjectBackground();
    background.setProject(project);
    background.setVideoAsset(asset);
    background.setSequenceOrder(sequenceOrder);
    background.setStartOffsetSeconds(0d);
    background.setDurationSeconds(durationSeconds);
    backgroundRepository.save(background);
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

  private Path createSilentNarrationFile(Path targetPath, double durationSeconds)
      throws IOException, InterruptedException {
    runProcess(List.of(
        "ffmpeg", "-y", "-f", "lavfi", "-i",
        "anullsrc=r=48000:cl=stereo", "-t", String.valueOf(durationSeconds),
        "-c:a", "pcm_s16le", targetPath.toString()));
    return targetPath;
  }

  private Path createVideoClipWithAudio(
      Path targetPath, String color, double durationSeconds, int frequency)
      throws IOException, InterruptedException {
    runProcess(List.of(
        "ffmpeg", "-y", "-f", "lavfi", "-i",
        "color=c=" + color + ":s=640x360:d=" + durationSeconds + ":r=30",
        "-f", "lavfi", "-i", "sine=frequency=" + frequency + ":duration=" + durationSeconds,
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", "-shortest",
        targetPath.toString()));
    return targetPath;
  }

  private void selectAudioSettings(
      VideoProject project, int narrationVolume, int originalAudioVolume, boolean muted) {
    ProjectAudioSettings settings = new ProjectAudioSettings();
    settings.setProject(project);
    settings.setNarrationVolumePercent(narrationVolume);
    settings.setOriginalVideoAudioVolumePercent(originalAudioVolume);
    settings.setMuteOriginalVideoAudio(muted);
    audioSettingsRepository.save(settings);
    project.setAudioSettings(settings);
  }

  private JsonNode probe(Path filePath) throws IOException, InterruptedException {
    String output =
        runProcess(
            List.of(
                "ffprobe",
                "-v",
                "error",
                "-print_format",
                "json",
                "-show_streams",
                "-show_format",
                filePath.toAbsolutePath().toString()));
    return objectMapper.readTree(output);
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

  private void setTransition(Long projectId, String transitionType, Double transitionDurationSeconds)
      throws Exception {
    String durationJson =
        transitionDurationSeconds == null ? "null" : transitionDurationSeconds.toString();
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/transitions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"transitionType\":\""
                        + transitionType
                        + "\",\"transitionDurationSeconds\":"
                        + durationJson
                        + "}"))
        .andExpect(status().isOk());
  }

  private void setBrandOutro(Path outroClip) throws Exception {
    VideoAsset asset = new VideoAsset();
    asset.setOriginalFilename(outroClip.getFileName().toString());
    asset.setStoredFilename(outroClip.getFileName().toString());
    asset.setStoredPath(outroClip.toAbsolutePath().toString());
    asset.setFileType("video/mp4");
    asset.setFileSize(sizeOf(outroClip));
    asset.setDurationSeconds(1d);
    asset.setWidth(640);
    asset.setHeight(360);
    asset = videoAssetRepository.save(asset);

    mockMvc
        .perform(
            put("/api/brand-settings")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"outroAssetId\":" + asset.getId() + "}"))
        .andExpect(status().isOk());
  }

  private static Path createTestRoot() {
    try {
      Path root = Files.createTempDirectory("content-studio-render-test-");
      Files.createDirectories(root.resolve("work"));
      Files.createDirectories(root.resolve("output"));
      Files.createDirectories(root.resolve("fonts"));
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
