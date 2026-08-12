package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.api.dto.VoiceGenerationResponse;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class VoiceGenerationServiceIntegrationTest {

  private static final Path TEST_ROOT = createTestRoot();
  private static final Path NARRATION_DIR = TEST_ROOT.resolve("narrations");
  private static final Path TTS_WORK_DIR = TEST_ROOT.resolve("tts-work");

  @Autowired private VoiceGenerationService voiceGenerationService;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private NarrationAudioRepository narrationAudioRepository;
  @Autowired private AudioMetadataExtractor audioMetadataExtractor;

  @MockBean private TextToSpeechService textToSpeechService;

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("app.narration-storage.directory", () -> NARRATION_DIR.toString());
    registry.add("app.tts.working-directory", () -> TTS_WORK_DIR.toString());
    registry.add("app.tts.provider", () -> "LOCAL");
    registry.add("app.tts.default-voice-id", () -> "kevin16");
  }

  @AfterEach
  void cleanOutput() throws IOException {
    deleteRecursively(NARRATION_DIR);
    Files.createDirectories(NARRATION_DIR);
    deleteRecursively(TTS_WORK_DIR);
    Files.createDirectories(TTS_WORK_DIR);
  }

  @Test
  void persistsNarrationAudioAndUpdatesProjectStatus() throws Exception {
    VideoProject project = createProject();
    Path sourceAudio = createNarrationFile(TEST_ROOT.resolve("voice-1.wav"), 1d);
    when(textToSpeechService.generateNarration(any(VideoProject.class), eq("kevin16")))
        .thenReturn(TextToSpeechGenerationResult.ready(sourceAudio, "kevin16"));

    VoiceGenerationResponse response = voiceGenerationService.generateVoice(project.getId(), "kevin16");

    assertThat(response.state()).isEqualTo(VoiceGenerationState.READY.name());
    assertThat(response.narrationAudio()).isNotNull();

    NarrationAudio saved = narrationAudioRepository.findByProjectId(project.getId()).orElseThrow();
    assertThat(saved.getSelectedVoice()).isEqualTo("kevin16");
    assertThat(saved.getFormat()).isEqualTo("wav");
    assertThat(Files.exists(Path.of(saved.getFilePath()))).isTrue();
    assertThat(audioMetadataExtractor.extract(Path.of(saved.getFilePath())).durationSeconds()).isPositive();
    assertThat(projectRepository.findById(project.getId()).orElseThrow().getStatus())
        .isEqualTo(ProjectStatus.VOICE_READY);
  }

  @Test
  void regeneratesNarrationAndDeletesPreviousFile() throws Exception {
    VideoProject project = createProject();
    Path firstSource = createNarrationFile(TEST_ROOT.resolve("voice-a.wav"), 1d);
    Path secondSource = createNarrationFile(TEST_ROOT.resolve("voice-b.wav"), 1d);

    when(textToSpeechService.generateNarration(any(VideoProject.class), eq("kevin16")))
        .thenReturn(TextToSpeechGenerationResult.ready(firstSource, "kevin16"))
        .thenReturn(TextToSpeechGenerationResult.ready(secondSource, "kevin16"));

    VoiceGenerationResponse first = voiceGenerationService.generateVoice(project.getId(), "kevin16");
    NarrationAudio persistedFirst = narrationAudioRepository.findByProjectId(project.getId()).orElseThrow();
    Path firstAudio = Path.of(persistedFirst.getFilePath());
    assertThat(Files.exists(firstAudio)).isTrue();

    VoiceGenerationResponse second = voiceGenerationService.generateVoice(project.getId(), "kevin16");
    NarrationAudio persistedSecond = narrationAudioRepository.findByProjectId(project.getId()).orElseThrow();
    Path secondAudio = Path.of(persistedSecond.getFilePath());

    assertThat(second.state()).isEqualTo(VoiceGenerationState.READY.name());
    assertThat(secondAudio).isNotEqualTo(firstAudio);
    assertThat(Files.exists(secondAudio)).isTrue();
    assertThat(Files.exists(firstAudio)).isFalse();
    assertThat(projectRepository.findById(project.getId()).orElseThrow().getStatus())
        .isEqualTo(ProjectStatus.VOICE_READY);
  }

  private VideoProject createProject() {
    VideoProject project = new VideoProject();
    project.setProjectName("Voice generation test");
    project.setStoryText("A local narration test with enough words to synthesize real audio.");
    return projectRepository.save(project);
  }

  private Path createNarrationFile(Path targetPath, double durationSeconds)
      throws IOException, InterruptedException {
    Files.createDirectories(targetPath.getParent());
    Process process =
        new ProcessBuilder(
                "ffmpeg",
                "-y",
                "-f",
                "lavfi",
                "-i",
                "sine=frequency=1000:duration=" + durationSeconds,
                "-c:a",
                "pcm_s16le",
                targetPath.toAbsolutePath().toString())
            .redirectErrorStream(true)
            .start();
    String output = new String(process.getInputStream().readAllBytes());
    if (!process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS) || process.exitValue() != 0) {
      throw new IllegalStateException("Unable to create test narration file: " + output);
    }
    return targetPath;
  }

  private static Path createTestRoot() {
    try {
      Path root = Files.createTempDirectory("content-studio-tts-test-");
      Files.createDirectories(root.resolve("narrations"));
      Files.createDirectories(root.resolve("tts-work"));
      return root;
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to create the TTS test root", exception);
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
