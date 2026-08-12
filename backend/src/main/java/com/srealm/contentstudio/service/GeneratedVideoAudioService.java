package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.api.dto.ProjectAudioSettingsRequest;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.TransitionType;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.ProjectAudioSettingsRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.exception.GeneratedVideoNotFoundException;
import com.srealm.contentstudio.service.exception.NarrationAudioNotFoundException;
import com.srealm.contentstudio.service.exception.VideoRenderException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class GeneratedVideoAudioService {

  private final GeneratedVideoRepository generatedVideoRepository;
  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationRepository;
  private final VideoProjectBackgroundRepository backgroundRepository;
  private final ProjectAudioSettingsRepository audioSettingsRepository;
  private final FfmpegProcessService ffmpegProcessService;
  private final VideoMetadataExtractor metadataExtractor;

  public GeneratedVideoAudioService(
      GeneratedVideoRepository generatedVideoRepository,
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationRepository,
      VideoProjectBackgroundRepository backgroundRepository,
      ProjectAudioSettingsRepository audioSettingsRepository,
      FfmpegProcessService ffmpegProcessService,
      VideoMetadataExtractor metadataExtractor) {
    this.generatedVideoRepository = generatedVideoRepository;
    this.projectRepository = projectRepository;
    this.narrationRepository = narrationRepository;
    this.backgroundRepository = backgroundRepository;
    this.audioSettingsRepository = audioSettingsRepository;
    this.ffmpegProcessService = ffmpegProcessService;
    this.metadataExtractor = metadataExtractor;
  }

  @Transactional
  public GeneratedVideoResponse apply(Long videoId, ProjectAudioSettingsRequest request) {
    GeneratedVideo video = generatedVideoRepository.findById(videoId)
        .orElseThrow(() -> new GeneratedVideoNotFoundException("Generated video not found: " + videoId));
    VideoProject project = projectRepository.findById(video.getProjectId())
        .orElseThrow(() -> new GeneratedVideoNotFoundException("Project source not found for generated video: " + videoId));
    var narration = narrationRepository.findByProjectId(project.getId())
        .orElseThrow(() -> new NarrationAudioNotFoundException("Narration audio not found: " + project.getId()));
    List<VideoProjectBackground> backgrounds =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(project.getId());
    if (backgrounds.isEmpty()) {
      throw new VideoRenderException("Background sources are unavailable for audio adjustment");
    }

    Path oldPath = Path.of(video.getFilePath());
    Path narrationPath = Path.of(narration.getFilePath());
    if (!Files.isRegularFile(oldPath) || !Files.isRegularFile(narrationPath)) {
      throw new VideoRenderException("Generated video or narration source is missing");
    }
    for (VideoProjectBackground background : backgrounds) {
      if (!Files.isRegularFile(Path.of(background.getVideoAsset().getStoredPath()))) {
        throw new VideoRenderException("A background audio source is missing");
      }
    }

    String baseName = stripExtension(video.getFileName());
    String newFileName = baseName + "-audio-" + System.currentTimeMillis() + ".mp4";
    Path newPath = oldPath.resolveSibling(newFileName);
    try {
      remuxAudio(video, project, narrationPath, narration.getDurationSeconds(), backgrounds, request, newPath);
      VideoMetadata metadata = metadataExtractor.extract(newPath);
      if (metadata.durationSeconds() <= 0 || metadata.width() == null || metadata.height() == null || !hasAudioTrack(newPath)) {
        throw new VideoRenderException("Adjusted generated video failed validation");
      }

      ProjectAudioSettings settings = audioSettingsRepository.findByProjectId(project.getId()).orElseGet(() -> {
        ProjectAudioSettings created = new ProjectAudioSettings();
        created.setProject(project);
        project.setAudioSettings(created);
        return created;
      });
      settings.setNarrationVolumePercent(request.narrationVolumePercent());
      settings.setOriginalVideoAudioVolumePercent(request.originalVideoAudioVolumePercent());
      settings.setMuteOriginalVideoAudio(request.muteOriginalVideoAudio());
      audioSettingsRepository.save(settings);

      video.setFilePath(newPath.toAbsolutePath().toString());
      video.setFileName(newFileName);
      video.setFileSize(Files.size(newPath));
      video.setDurationSeconds(metadata.durationSeconds());
      video.setWidth(metadata.width());
      video.setHeight(metadata.height());
      video.setNarrationVolumePercent(request.narrationVolumePercent());
      video.setOriginalVideoAudioVolumePercent(request.originalVideoAudioVolumePercent());
      video.setMuteOriginalVideoAudio(request.muteOriginalVideoAudio());
      GeneratedVideo saved = generatedVideoRepository.save(video);

      if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            try {
              Files.deleteIfExists(oldPath);
            } catch (IOException ignored) {
              // A stale prior version is safer than deleting before the validated replacement commits.
            }
          }
        });
      }
      return GeneratedVideoResponse.from(saved);
    } catch (RuntimeException | IOException exception) {
      deleteQuietly(newPath);
      if (exception instanceof VideoRenderException renderException) throw renderException;
      throw new VideoRenderException("Unable to apply generated video audio settings", exception);
    }
  }

  private void remuxAudio(
      GeneratedVideo video,
      VideoProject project,
      Path narrationPath,
      double narrationDuration,
      List<VideoProjectBackground> backgrounds,
      ProjectAudioSettingsRequest request,
      Path outputPath) {
    List<String> command = new ArrayList<>();
    command.add("-y");
    command.add("-i");
    command.add(Path.of(video.getFilePath()).toAbsolutePath().toString());
    command.add("-i");
    command.add(narrationPath.toAbsolutePath().toString());

    List<Integer> inputIndexes = new ArrayList<>();
    int inputIndex = 2;
    for (VideoProjectBackground background : backgrounds) {
      Path source = Path.of(background.getVideoAsset().getStoredPath());
      if (hasAudioTrack(source)) {
        command.add("-ss");
        command.add(seconds(background.getStartOffsetSeconds()));
        command.add("-t");
        command.add(seconds(background.getDurationSeconds()));
        command.add("-i");
        command.add(source.toAbsolutePath().toString());
      } else {
        command.add("-f");
        command.add("lavfi");
        command.add("-t");
        command.add(seconds(background.getDurationSeconds()));
        command.add("-i");
        command.add("anullsrc=r=48000:cl=stereo");
      }
      inputIndexes.add(inputIndex++);
    }

    StringBuilder filter = new StringBuilder();
    filter.append("[1:a]aresample=48000,aformat=sample_fmts=fltp:channel_layouts=stereo,")
        .append("apad=whole_dur=").append(seconds(narrationDuration))
        .append(",atrim=0:").append(seconds(narrationDuration))
        .append(",volume=").append(seconds(request.narrationVolumePercent() / 100d)).append("[narration];");
    for (int index = 0; index < backgrounds.size(); index++) {
      filter.append('[').append(inputIndexes.get(index)).append(":a]")
          .append("aresample=48000,aformat=sample_fmts=fltp:channel_layouts=stereo,")
          .append("apad=pad_dur=").append(seconds(backgrounds.get(index).getDurationSeconds()))
          .append(",atrim=0:").append(seconds(backgrounds.get(index).getDurationSeconds()))
          .append("[clip").append(index).append("];" );
    }

    String backgroundLabel;
    if (backgrounds.size() == 1) {
      backgroundLabel = "clip0";
    } else if (project.getTransitionType() != TransitionType.NONE) {
      String previous = "clip0";
      for (int index = 1; index < backgrounds.size(); index++) {
        String output = "cross" + index;
        filter.append('[').append(previous).append("][clip").append(index).append("]")
            .append("acrossfade=d=").append(seconds(project.getTransitionDurationSeconds())).append(":c1=tri:c2=tri[")
            .append(output).append("];" );
        previous = output;
      }
      backgroundLabel = previous;
    } else {
      for (int index = 0; index < backgrounds.size(); index++) filter.append("[clip").append(index).append(']');
      filter.append("concat=n=").append(backgrounds.size()).append(":v=0:a=1[background];");
      backgroundLabel = "background";
    }

    double originalGain = request.muteOriginalVideoAudio() ? 0d : request.originalVideoAudioVolumePercent() / 100d;
    filter.append('[').append(backgroundLabel).append("]apad,atrim=0:").append(seconds(narrationDuration))
        .append(",volume=").append(seconds(originalGain)).append("[original];")
        .append("[narration][original]amix=inputs=2:duration=first:dropout_transition=0:normalize=0,")
        .append("alimiter=limit=0.95[story];");

    double finalDuration = video.getDurationSeconds() == null ? narrationDuration : video.getDurationSeconds();
    String finalAudioLabel = "story";
    if (finalDuration > narrationDuration + 0.05d) {
      filter.append("[0:a]atrim=start=").append(seconds(narrationDuration)).append(":end=")
          .append(seconds(finalDuration)).append(",asetpts=PTS-STARTPTS[tail];")
          .append("[story][tail]concat=n=2:v=0:a=1[finalaudio]");
      finalAudioLabel = "finalaudio";
    } else {
      filter.setLength(filter.length() - 1);
    }

    command.add("-filter_complex");
    command.add(filter.toString());
    command.add("-map");
    command.add("0:v:0");
    command.add("-map");
    command.add("[" + finalAudioLabel + "]");
    command.add("-c:v");
    command.add("copy");
    command.add("-c:a");
    command.add("aac");
    command.add("-b:a");
    command.add("192k");
    command.add("-movflags");
    command.add("+faststart");
    command.add(outputPath.toAbsolutePath().toString());

    var result = ffmpegProcessService.run(command, outputPath.getParent(), Duration.ofMinutes(10), "Unable to apply audio settings");
    if (result.exitCode() != 0) throw new VideoRenderException("FFmpeg failed while applying generated video audio settings");
  }

  private boolean hasAudioTrack(Path path) {
    Process process;
    try {
      process = new ProcessBuilder(List.of("ffprobe", "-v", "error", "-select_streams", "a", "-show_entries", "stream=index", "-of", "csv=p=0", path.toAbsolutePath().toString())).start();
      String stdout;
      String stderr;
      try (InputStream out = process.getInputStream(); InputStream err = process.getErrorStream()) {
        stdout = new String(out.readAllBytes(), StandardCharsets.UTF_8);
        stderr = new String(err.readAllBytes(), StandardCharsets.UTF_8);
      }
      if (!process.waitFor(30, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new VideoRenderException("ffprobe timed out while inspecting a background audio source");
      }
      if (process.exitValue() != 0) throw new VideoRenderException(stderr.isBlank() ? "Unable to inspect a background audio source" : stderr.trim());
      return !stdout.isBlank();
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to inspect a background audio source", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new VideoRenderException("Audio source inspection was interrupted", exception);
    }
  }

  private String seconds(double value) { return String.format(Locale.ROOT, "%.3f", value); }
  private String stripExtension(String name) { int dot = name.lastIndexOf('.'); return dot > 0 ? name.substring(0, dot) : name; }
  private void deleteQuietly(Path path) { try { Files.deleteIfExists(path); } catch (IOException ignored) {} }
}
