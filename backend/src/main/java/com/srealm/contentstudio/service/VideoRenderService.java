package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.GeneratedVideoResponse;
import com.srealm.contentstudio.domain.BrandSettings;
import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.ProjectAudioSettings;
import com.srealm.contentstudio.domain.SubtitleSegment;
import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.SubtitleStyleSettings;
import com.srealm.contentstudio.domain.TransitionType;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.SubtitleSegmentRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.service.exception.NarrationAudioNotFoundException;
import com.srealm.contentstudio.service.exception.VideoRenderException;
import com.srealm.contentstudio.service.exception.VideoProjectNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoRenderService {

  private static final Logger LOGGER = LoggerFactory.getLogger(VideoRenderService.class);
  private static final int TARGET_WIDTH = 1920;
  private static final int TARGET_HEIGHT = 1080;
  private static final int TARGET_FRAME_RATE = 30;
  private static final double MIN_TRANSITION_DURATION_SECONDS = 0.2d;
  private static final double MAX_TRANSITION_DURATION_SECONDS = 1.5d;

  private final VideoProjectRepository projectRepository;
  private final NarrationAudioRepository narrationAudioRepository;
  private final VideoProjectBackgroundRepository backgroundRepository;
  private final SubtitleSegmentRepository subtitleSegmentRepository;
  private final SubtitleFontCatalogService subtitleFontCatalogService;
  private final BrandSettingsService brandSettingsService;
  private final GeneratedVideoService generatedVideoService;
  private final FfmpegProcessService ffmpegProcessService;
  private final VideoMetadataExtractor videoMetadataExtractor;
  private final VideoRenderProperties renderProperties;
  private final SubtitleTimingService subtitleTimingService;

  public VideoRenderService(
      VideoProjectRepository projectRepository,
      NarrationAudioRepository narrationAudioRepository,
      VideoProjectBackgroundRepository backgroundRepository,
      SubtitleSegmentRepository subtitleSegmentRepository,
      SubtitleFontCatalogService subtitleFontCatalogService,
      BrandSettingsService brandSettingsService,
      GeneratedVideoService generatedVideoService,
      FfmpegProcessService ffmpegProcessService,
      VideoMetadataExtractor videoMetadataExtractor,
      VideoRenderProperties renderProperties,
      SubtitleTimingService subtitleTimingService) {
    this.projectRepository = projectRepository;
    this.narrationAudioRepository = narrationAudioRepository;
    this.backgroundRepository = backgroundRepository;
    this.subtitleSegmentRepository = subtitleSegmentRepository;
    this.subtitleFontCatalogService = subtitleFontCatalogService;
    this.brandSettingsService = brandSettingsService;
    this.generatedVideoService = generatedVideoService;
    this.ffmpegProcessService = ffmpegProcessService;
    this.videoMetadataExtractor = videoMetadataExtractor;
    this.renderProperties = renderProperties;
    this.subtitleTimingService = subtitleTimingService;
  }

  public GeneratedVideoResponse renderProject(Long projectId) {
    return renderProject(projectId, false);
  }

  public GeneratedVideoResponse renderProject(Long projectId, boolean subtitlesEnabled) {
    RenderPlan plan = loadRenderPlan(projectId, subtitlesEnabled);
    validateSourceFiles(plan);

    Path outputDirectory = ensureDirectory(renderProperties.getOutputDirectory(), "rendered video output");
    Path workingDirectory = createWorkingDirectory(projectId);
    String fileName = buildOutputFileName(plan.project(), plan.finalDurationSeconds());
    Path outputFile = outputDirectory.resolve(fileName);

    var generatedVideo =
        generatedVideoService.createRenderingRecord(
            plan.project().getId(),
            fileName,
            outputFile,
            plan.finalDurationSeconds(),
            TARGET_WIDTH,
            TARGET_HEIGHT,
            (int) Math.round(plan.narrationVolumeGain() * 100d),
            (int) Math.round(plan.originalAudioVolumeGain() * 100d),
            plan.muteOriginalVideoAudio());

    try {
      renderVideo(plan, workingDirectory, outputFile);
      long fileSize = Files.size(outputFile);
      VideoMetadata metadata = videoMetadataExtractor.extract(outputFile);
      generatedVideoService.markCompleted(generatedVideo.getId(), metadata, fileSize);
      return generatedVideoService.getGeneratedVideo(generatedVideo.getId());
    } catch (RuntimeException exception) {
      LOGGER.error("Video render failed for project {}: {}", projectId, exception.getMessage(), exception);
      generatedVideoService.markFailed(generatedVideo.getId());
      deleteQuietly(outputFile);
      throw exception;
    } catch (IOException exception) {
      LOGGER.error("Unable to inspect the rendered file for project {}", projectId, exception);
      generatedVideoService.markFailed(generatedVideo.getId());
      deleteQuietly(outputFile);
      throw new VideoRenderException("Unable to inspect the rendered video output", exception);
    } finally {
      deleteRecursively(workingDirectory);
    }
  }

  @Transactional(readOnly = true)
  RenderPlan loadRenderPlan(Long projectId, boolean subtitlesEnabled) {
    VideoProject project =
        projectRepository
            .findById(projectId)
            .orElseThrow(() -> new VideoProjectNotFoundException("Video project not found: " + projectId));

    NarrationAudio narrationAudio =
        narrationAudioRepository
            .findByProjectId(projectId)
            .orElseThrow(() -> new NarrationAudioNotFoundException("Narration audio not found: " + projectId));

    if (narrationAudio.getFilePath() == null || narrationAudio.getFilePath().isBlank()) {
      throw new VideoRenderException("Narration audio file path is missing");
    }

    List<RenderClip> clips =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId).stream()
            .map(this::toRenderClip)
            .toList();

    if (clips.isEmpty()) {
      throw new VideoRenderException("At least one background clip must be selected before rendering");
    }

    TransitionType transitionType =
        project.getTransitionType() == null ? TransitionType.CROSSFADE : project.getTransitionType();
    double transitionDuration =
        project.getTransitionDurationSeconds() == null ? 0.4d : project.getTransitionDurationSeconds();
    if (transitionType != TransitionType.NONE) {
      if (transitionDuration < MIN_TRANSITION_DURATION_SECONDS) {
        throw new VideoRenderException("Transition duration must be at least 0.2 seconds");
      }
      if (transitionDuration > MAX_TRANSITION_DURATION_SECONDS) {
        throw new VideoRenderException("Crossfade duration is too long");
      }
      double minClipDuration = clips.stream().mapToDouble(RenderClip::durationSeconds).min().orElse(0d);
      if (clips.size() > 1 && transitionDuration >= minClipDuration) {
        throw new VideoRenderException("Crossfade duration is too long for the selected clips");
      }
    }

    List<SubtitleSegment> subtitleSegments = List.of();
    RenderSubtitleStyle subtitleStyle = RenderSubtitleStyle.defaults();
    SubtitleDisplayMode subtitleDisplayMode = SubtitleDisplayMode.SENTENCE;
    if (subtitlesEnabled) {
      subtitleSegments =
          subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(projectId).stream()
              .toList();
      if (subtitleSegments.isEmpty()) {
        throw new VideoRenderException("Subtitles were enabled but no subtitle segments exist");
      }
      SubtitleStyleSettings settings = project.getSubtitleStyleSettings();
      if (settings != null) {
        subtitleDisplayMode = settings.getDisplayMode();
        subtitleStyle = new RenderSubtitleStyle(
            subtitleFontCatalogService.resolveForRender(settings.getFontFamily()), settings.getFontSize(),
            settings.getTextColor(), settings.getOutlineColor(), settings.getOutlineWidth(), settings.getPosition(),
            settings.isBold(), settings.isBackgroundEnabled(), settings.getBackgroundColor(), settings.getBackgroundOpacity());
      } else {
        subtitleStyle = subtitleStyle.withFont(subtitleFontCatalogService.resolveForRender(subtitleStyle.fontFamily()));
      }
    }

    BrandSettings brandSettings = brandSettingsService.findOrCreate();
    RenderOutro outro = null;
    if (brandSettings.getOutroAsset() != null) {
      outro = toRenderOutro(brandSettings.getOutroAsset());
    }

    ProjectAudioSettings audioSettings = project.getAudioSettings();
    double narrationVolumeGain =
        (audioSettings == null
                ? ProjectAudioSettings.DEFAULT_NARRATION_VOLUME_PERCENT
                : audioSettings.getNarrationVolumePercent())
            / 100d;
    double originalAudioVolumeGain =
        audioSettings != null && audioSettings.isMuteOriginalVideoAudio()
            ? 0d
            : (audioSettings == null
                    ? ProjectAudioSettings.DEFAULT_ORIGINAL_VIDEO_AUDIO_VOLUME_PERCENT
                    : audioSettings.getOriginalVideoAudioVolumePercent())
                / 100d;

    return new RenderPlan(
        project.getId(),
        project.getProjectName(),
        Path.of(narrationAudio.getFilePath()),
        narrationAudio.getDurationSeconds(),
        clips,
        subtitleSegments,
        subtitleStyle,
        subtitleDisplayMode,
        subtitlesEnabled,
        transitionType,
        transitionDuration,
        narrationVolumeGain,
        originalAudioVolumeGain,
        audioSettings != null && audioSettings.isMuteOriginalVideoAudio(),
        outro);
  }

  private void renderVideo(RenderPlan plan, Path workingDirectory, Path outputFile) {
    ensureDirectory(workingDirectory, "FFmpeg working");

    List<Path> normalizedSegments = new ArrayList<>(plan.clips().size());
    Path subtitleFile = null;
    Path backgroundTimelineFile = null;
    Path mainRenderFile = null;
    Path outroRenderFile = null;
    try {
      for (int index = 0; index < plan.clips().size(); index++) {
        RenderClip clip = plan.clips().get(index);
        Path normalizedPath = workingDirectory.resolve(String.format(Locale.ROOT, "segment-%03d.mp4", index + 1));
        normalizeClip(clip, normalizedPath);
        normalizedSegments.add(normalizedPath);
      }

      backgroundTimelineFile = workingDirectory.resolve("backgrounds.mp4");
      buildBackgroundTimeline(plan, normalizedSegments, workingDirectory, backgroundTimelineFile);

      if (plan.subtitlesEnabled()) {
        subtitleFile = workingDirectory.resolve("subtitles.ass");
        writeSubtitleFile(
            subtitleFile,
            plan.subtitleSegments(),
            plan.subtitleStyle(),
            plan.subtitleDisplayMode());
      }

      mainRenderFile =
          plan.outro() == null ? outputFile : workingDirectory.resolve("main-content.mp4");
      renderMainContent(plan, backgroundTimelineFile, subtitleFile, mainRenderFile, workingDirectory);

      if (plan.outro() != null) {
        outroRenderFile = workingDirectory.resolve("brand-outro.mp4");
        normalizeOutro(plan.outro(), outroRenderFile, workingDirectory);
        appendOutro(mainRenderFile, outroRenderFile, outputFile, workingDirectory);
      }
    } finally {
      for (Path normalizedSegment : normalizedSegments) {
        deleteQuietly(normalizedSegment);
      }
      deleteQuietly(backgroundTimelineFile);
      deleteQuietly(subtitleFile);
      if (plan.outro() != null) {
        deleteQuietly(outroRenderFile);
        deleteQuietly(mainRenderFile);
      }
    }
  }

  private void buildBackgroundTimeline(
      RenderPlan plan, List<Path> normalizedSegments, Path workingDirectory, Path outputFile) {
    if (normalizedSegments.size() == 1 || plan.transitionType() == TransitionType.NONE) {
      copyOrConcatSegments(normalizedSegments, workingDirectory, outputFile);
      return;
    }

    List<String> command = new ArrayList<>();
    command.add("-y");
    for (Path segment : normalizedSegments) {
      command.add("-i");
      command.add(segment.getFileName().toString());
    }

    StringBuilder filterComplex = new StringBuilder();
    filterComplex.append("[0:v]setpts=PTS-STARTPTS[v0];");
    filterComplex.append("[0:a]asetpts=PTS-STARTPTS[a0];");
    for (int index = 1; index < normalizedSegments.size(); index++) {
      filterComplex
          .append("[")
          .append(index)
          .append(":v]setpts=PTS-STARTPTS[v")
          .append(index)
          .append("];");
      filterComplex
          .append("[")
          .append(index)
          .append(":a]asetpts=PTS-STARTPTS[a")
          .append(index)
          .append("];");
    }

    double currentDuration = plan.clips().get(0).durationSeconds();
    String previousLabel = "v0";
    String previousAudioLabel = "a0";
    for (int index = 1; index < normalizedSegments.size(); index++) {
      double offset = currentDuration - plan.transitionDurationSeconds();
      if (offset < 0d) {
        throw new VideoRenderException("Crossfade duration is too long for the selected clips");
      }
      String nextLabel = "x" + index;
      filterComplex
          .append("[")
          .append(previousLabel)
          .append("][v")
          .append(index)
          .append("]xfade=")
          .append(xfadeOptions(plan.transitionType()))
          .append(":duration=")
          .append(formatSeconds(plan.transitionDurationSeconds()))
          .append(":offset=")
          .append(formatSeconds(offset))
          .append("[")
          .append(nextLabel)
          .append("];");
      currentDuration += plan.clips().get(index).durationSeconds() - plan.transitionDurationSeconds();
      previousLabel = nextLabel;

      String nextAudioLabel = "ax" + index;
      filterComplex
          .append("[")
          .append(previousAudioLabel)
          .append("][a")
          .append(index)
          .append("]acrossfade=d=")
          .append(formatSeconds(plan.transitionDurationSeconds()))
          .append(":c1=tri:c2=tri[")
          .append(nextAudioLabel)
          .append("];");
      previousAudioLabel = nextAudioLabel;
    }

    filterComplex
        .append("[")
        .append(previousLabel)
        .append("]fps=")
        .append(TARGET_FRAME_RATE)
        .append(",format=yuv420p[v]");
    filterComplex
        .append(";[")
        .append(previousAudioLabel)
        .append("]aresample=48000,aformat=sample_fmts=fltp:channel_layouts=stereo[a]");

    command.add("-filter_complex");
    command.add(filterComplex.toString());
    command.add("-map");
    command.add("[v]");
    command.add("-map");
    command.add("[a]");
    command.add("-c:v");
    command.add("libx264");
    command.add("-preset");
    command.add("veryfast");
    command.add("-crf");
    command.add("20");
    command.add("-pix_fmt");
    command.add("yuv420p");
    command.add("-c:a");
    command.add("aac");
    command.add("-b:a");
    command.add("192k");
    command.add(outputFile.toAbsolutePath().toString());

    var result =
        ffmpegProcessService.run(
            command, workingDirectory, Duration.ofMinutes(10), "Unable to build the background timeline");

    if (result.exitCode() != 0) {
      throw new VideoRenderException(buildProcessError("transition", outputFile, result.stderr()));
    }
  }

  private void copyOrConcatSegments(List<Path> normalizedSegments, Path workingDirectory, Path outputFile) {
    if (normalizedSegments.size() == 1) {
      try {
        Files.copy(normalizedSegments.get(0), outputFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException exception) {
        throw new VideoRenderException("Unable to prepare the background timeline", exception);
      }
      return;
    }

    Path concatListFile = workingDirectory.resolve("concat.txt");
    writeConcatList(concatListFile, normalizedSegments);
    concatSegments(concatListFile, outputFile, workingDirectory);
  }

  private void renderMainContent(
      RenderPlan plan, Path backgroundVideo, Path subtitleFile, Path outputFile, Path workingDirectory) {
    double timelineDuration = plan.backgroundTimelineDurationSeconds();
    double padding = Math.max(0d, plan.narrationDurationSeconds() - timelineDuration);

    List<String> command = new ArrayList<>();
    command.add("-y");
    command.add("-i");
    command.add(backgroundVideo.toAbsolutePath().toString());
    command.add("-i");
    command.add(plan.narrationPath().toAbsolutePath().toString());

    boolean burnSubtitles = subtitleFile != null && Files.exists(subtitleFile);
    command.add("-filter_complex");
    StringBuilder filters = new StringBuilder();
    if (burnSubtitles || padding > 0d) {
      filters.append("[0:v]");
      if (padding > 0d) {
        filters.append("tpad=stop_mode=clone:stop_duration=").append(formatSeconds(padding)).append(",");
      }
      if (burnSubtitles) {
        filters.append("subtitles=").append(subtitleFile.getFileName());
        subtitleFontCatalogService.fontDirectoryForRender()
            .ifPresent(directory -> filters.append(":fontsdir='").append(escapeFilterPath(directory)).append('\''));
        filters.append(',');
      }
      filters.append("format=yuv420p[v];");
    }
    appendProjectAudioMixFilter(filters, plan);
    if (filters.charAt(filters.length() - 1) == ';') {
      filters.setLength(filters.length() - 1);
    }
    command.add(filters.toString());
    command.add("-map");
    command.add(burnSubtitles || padding > 0d ? "[v]" : "0:v:0");
    command.add("-map");
    command.add("[a]");
    command.add("-t");
    command.add(formatSeconds(plan.narrationDurationSeconds()));
    command.add("-c:v");
    command.add("libx264");
    command.add("-preset");
    command.add("veryfast");
    command.add("-crf");
    command.add("20");
    command.add("-r");
    command.add(String.valueOf(TARGET_FRAME_RATE));
    command.add("-pix_fmt");
    command.add("yuv420p");
    command.add("-c:a");
    command.add("aac");
    command.add("-b:a");
    command.add("192k");
    command.add("-movflags");
    command.add("+faststart");
    command.add(outputFile.toAbsolutePath().toString());

    var result =
        ffmpegProcessService.run(
            command, workingDirectory, Duration.ofMinutes(10), "Unable to mux narration into the rendered video");

    if (result.exitCode() != 0) {
      throw new VideoRenderException(
          buildProcessError("mixing narration and original clip audio into", plan.narrationPath(), result.stderr()));
    }
  }

  private void appendProjectAudioMixFilter(StringBuilder filters, RenderPlan plan) {
    filters
        .append("[1:a]aresample=48000,asetpts=PTS-STARTPTS,volume=")
        .append(formatSeconds(plan.narrationVolumeGain()))
        .append("[narration];[0:a]aresample=48000,atrim=0:")
        .append(formatSeconds(plan.narrationDurationSeconds()))
        .append(",apad=pad_dur=")
        .append(formatSeconds(plan.narrationDurationSeconds()))
        .append(",atrim=0:")
        .append(formatSeconds(plan.narrationDurationSeconds()))
        .append(",asetpts=PTS-STARTPTS,volume=")
        .append(formatSeconds(plan.originalAudioVolumeGain()))
        .append("[original];[narration][original]amix=inputs=2:duration=first:dropout_transition=0:normalize=0,")
        .append("alimiter=limit=0.95[a];");
  }

  private void normalizeClip(RenderClip clip, Path outputFile) {
    List<String> command = new ArrayList<>();
    command.add("-y");
    if (clip.startOffsetSeconds() > 0d) {
      command.add("-ss");
      command.add(formatSeconds(clip.startOffsetSeconds()));
    }
    command.add("-i");
    command.add(clip.sourcePath().toAbsolutePath().toString());
    if (!clip.hasAudio()) {
      command.add("-f");
      command.add("lavfi");
      command.add("-i");
      command.add("anullsrc=r=48000:cl=stereo");
    }
    command.add("-t");
    command.add(formatSeconds(clip.durationSeconds()));
    command.add("-vf");
    command.add(
        "scale="
            + TARGET_WIDTH
            + ":"
            + TARGET_HEIGHT
            + ":force_original_aspect_ratio=decrease,pad="
            + TARGET_WIDTH
            + ":"
            + TARGET_HEIGHT
            + ":(ow-iw)/2:(oh-ih)/2,fps="
            + TARGET_FRAME_RATE
            + ",format=yuv420p");
    command.add("-map");
    command.add("0:v:0");
    command.add("-map");
    command.add(clip.hasAudio() ? "0:a:0" : "1:a:0");
    command.add("-af");
    command.add(
        "aresample=48000,aformat=sample_fmts=fltp:channel_layouts=stereo,"
            + "apad=pad_dur="
            + formatSeconds(clip.durationSeconds())
            + ",atrim=0:"
            + formatSeconds(clip.durationSeconds()));
    command.add("-c:v");
    command.add("libx264");
    command.add("-preset");
    command.add("veryfast");
    command.add("-crf");
    command.add("20");
    command.add("-pix_fmt");
    command.add("yuv420p");
    command.add("-c:a");
    command.add("aac");
    command.add("-b:a");
    command.add("192k");
    command.add(outputFile.toAbsolutePath().toString());

    var result =
        ffmpegProcessService.run(
            command, outputFile.getParent(), Duration.ofMinutes(5), "Unable to normalize a background clip");

    if (result.exitCode() != 0) {
      throw new VideoRenderException(buildProcessError("normalize", clip.sourcePath(), result.stderr()));
    }
  }

  private void normalizeOutro(RenderOutro outro, Path outputFile, Path workingDirectory) {
    List<String> command = new ArrayList<>();
    command.add("-y");
    command.add("-i");
    command.add(outro.sourcePath().toAbsolutePath().toString());
    if (!outro.hasAudio()) {
      command.add("-f");
      command.add("lavfi");
      command.add("-i");
      command.add("anullsrc=r=48000:cl=stereo");
    }

    command.add("-t");
    command.add(formatSeconds(outro.durationSeconds()));
    command.add("-vf");
    command.add(
        "scale="
            + TARGET_WIDTH
            + ":"
            + TARGET_HEIGHT
            + ":force_original_aspect_ratio=decrease,pad="
            + TARGET_WIDTH
            + ":"
            + TARGET_HEIGHT
            + ":(ow-iw)/2:(oh-ih)/2,fps="
            + TARGET_FRAME_RATE
            + ",format=yuv420p");
    command.add("-map");
    command.add("0:v:0");
    if (outro.hasAudio()) {
      command.add("-map");
      command.add("0:a:0");
    } else {
      command.add("-map");
      command.add("1:a:0");
      command.add("-shortest");
    }
    command.add("-c:v");
    command.add("libx264");
    command.add("-preset");
    command.add("veryfast");
    command.add("-crf");
    command.add("20");
    command.add("-r");
    command.add(String.valueOf(TARGET_FRAME_RATE));
    command.add("-pix_fmt");
    command.add("yuv420p");
    command.add("-c:a");
    command.add("aac");
    command.add("-b:a");
    command.add("192k");
    command.add("-movflags");
    command.add("+faststart");
    command.add(outputFile.toAbsolutePath().toString());

    var result =
        ffmpegProcessService.run(
            command, workingDirectory, Duration.ofMinutes(10), "Unable to normalize the outro asset");

    if (result.exitCode() != 0) {
      throw new VideoRenderException(buildProcessError("outro", outro.sourcePath(), result.stderr()));
    }
  }

  private void appendOutro(Path mainFile, Path outroFile, Path outputFile, Path workingDirectory) {
    Path concatListFile = workingDirectory.resolve("final-concat.txt");
    writeConcatList(concatListFile, List.of(mainFile, outroFile));
    concatSegments(concatListFile, outputFile, workingDirectory);
  }

  private void concatSegments(Path concatListFile, Path concatOutputFile, Path workingDirectory) {
    List<String> command =
        List.of(
            "-y",
            "-f",
            "concat",
            "-safe",
            "0",
            "-i",
            concatListFile.getFileName().toString(),
            "-c",
            "copy",
            concatOutputFile.toAbsolutePath().toString());
    var result =
        ffmpegProcessService.run(
            command, workingDirectory, Duration.ofMinutes(5), "Unable to concatenate video segments");

    if (result.exitCode() != 0) {
      throw new VideoRenderException(buildProcessError("concatenate", concatListFile, result.stderr()));
    }
  }

  void writeSubtitleFile(
      Path subtitleFile, List<SubtitleSegment> subtitleSegments, RenderSubtitleStyle style) {
    writeSubtitleFile(subtitleFile, subtitleSegments, style, SubtitleDisplayMode.SENTENCE);
  }

  void writeSubtitleFile(
      Path subtitleFile,
      List<SubtitleSegment> subtitleSegments,
      RenderSubtitleStyle style,
      SubtitleDisplayMode displayMode) {
    StringBuilder builder = new StringBuilder();
    builder.append("[Script Info]").append(System.lineSeparator());
    builder.append("ScriptType: v4.00+").append(System.lineSeparator());
    builder.append("PlayResX: ").append(TARGET_WIDTH).append(System.lineSeparator());
    builder.append("PlayResY: ").append(TARGET_HEIGHT).append(System.lineSeparator());
    builder.append("WrapStyle: 2").append(System.lineSeparator());
    builder.append("ScaledBorderAndShadow: yes").append(System.lineSeparator());
    builder.append(System.lineSeparator());
    builder.append("[V4+ Styles]").append(System.lineSeparator());
    builder.append(
        "Format: Name,Fontname,Fontsize,PrimaryColour,SecondaryColour,OutlineColour,BackColour,Bold,Italic,Underline,StrikeOut,ScaleX,ScaleY,Spacing,Angle,BorderStyle,Outline,Shadow,Alignment,MarginL,MarginR,MarginV,Encoding")
        .append(System.lineSeparator());
    int alignment = switch (style.position()) { case BOTTOM -> 2; case CENTER -> 5; case TOP -> 8; };
    int marginV = style.position() == SubtitlePosition.CENTER ? 0 : 72;
    int borderStyle = style.backgroundEnabled() ? 3 : 1;
    String backColour = style.backgroundEnabled()
        ? assColor(style.backgroundColor(), 255 - (int) Math.round(style.backgroundOpacity() * 2.55d))
        : "&HFF000000";
    builder.append("Style: Default,")
        .append(style.fontFamily()).append(',').append(style.fontSize()).append(',')
        .append(assColor(style.textColor(), 0)).append(",&H000000FF,")
        .append(assColor(style.outlineColor(), 0)).append(',').append(backColour).append(',')
        .append(style.bold() ? -1 : 0)
        .append(",0,0,0,100,100,0,0,").append(borderStyle).append(',')
        .append(formatSeconds(style.outlineWidth())).append(",0,").append(alignment)
        .append(",80,80,").append(marginV).append(",1")
        .append(System.lineSeparator());
    builder.append(System.lineSeparator());
    builder.append("[Events]").append(System.lineSeparator());
    builder.append("Format: Layer,Start,End,Style,Name,MarginL,MarginR,MarginV,Effect,Text")
        .append(System.lineSeparator());
    for (SubtitleCue cue : subtitleTimingService.createCues(displayMode, subtitleSegments)) {
      builder
          .append("Dialogue: 0,")
          .append(formatAssTimestamp(cue.startTimeSeconds()))
          .append(',')
          .append(formatAssTimestamp(cue.endTimeSeconds()))
          .append(",Default,,0,0,0,,")
          .append(escapeAssText(cue.text()))
          .append(System.lineSeparator());
    }

    try {
      Files.writeString(subtitleFile, builder.toString(), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to prepare subtitle overlay data", exception);
    }
  }

  private String assColor(String hex, int alpha) {
    String normalized = hex.substring(1).toUpperCase(Locale.ROOT);
    String red = normalized.substring(0, 2);
    String green = normalized.substring(2, 4);
    String blue = normalized.substring(4, 6);
    return String.format(Locale.ROOT, "&H%02X%s%s%s", Math.max(0, Math.min(255, alpha)), blue, green, red);
  }

  private void writeConcatList(Path concatListFile, List<Path> normalizedSegments) {
    String content =
        normalizedSegments.stream()
            .map(segment -> "file '" + segment.getFileName().toString().replace("'", "'\\''") + "'")
            .collect(Collectors.joining(System.lineSeparator()));
    try {
      Files.writeString(concatListFile, content, StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to prepare the background concatenation list", exception);
    }
  }

  private void validateSourceFiles(RenderPlan plan) {
    if (!Files.exists(plan.narrationPath())) {
      throw new VideoRenderException("Narration audio file is missing");
    }

    for (RenderClip clip : plan.clips()) {
      if (!Files.exists(clip.sourcePath())) {
        throw new VideoRenderException(
            "Background video file is missing: " + clip.originalFilename());
      }
    }

    if (plan.outro() != null && !Files.exists(plan.outro().sourcePath())) {
      throw new VideoRenderException("Brand outro video file is missing: " + plan.outro().originalFilename());
    }
  }

  private RenderClip toRenderClip(VideoProjectBackground background) {
    VideoAsset asset = background.getVideoAsset();
    double durationSeconds = resolveDurationSeconds(background, asset);
    double startOffsetSeconds =
        background.getStartOffsetSeconds() == null ? 0d : Math.max(0d, background.getStartOffsetSeconds());
    Path sourcePath = Path.of(asset.getStoredPath());
    return new RenderClip(
        sourcePath,
        asset.getOriginalFilename(),
        startOffsetSeconds,
        durationSeconds,
        background.getSequenceOrder(),
        Files.isRegularFile(sourcePath) && hasAudioTrack(sourcePath));
  }

  private RenderOutro toRenderOutro(VideoAsset asset) {
    Path sourcePath = Path.of(asset.getStoredPath());
    double durationSeconds = resolveVideoDuration(asset, sourcePath);
    boolean hasAudio = hasAudioTrack(sourcePath);
    return new RenderOutro(sourcePath, asset.getOriginalFilename(), durationSeconds, hasAudio);
  }

  private double resolveDurationSeconds(VideoProjectBackground background, VideoAsset asset) {
    if (background.getDurationSeconds() != null && background.getDurationSeconds() > 0d) {
      return background.getDurationSeconds();
    }
    if (asset.getDurationSeconds() != null && asset.getDurationSeconds() > 0d) {
      return asset.getDurationSeconds();
    }
    return 1d;
  }

  private double resolveVideoDuration(VideoAsset asset, Path sourcePath) {
    if (asset.getDurationSeconds() != null && asset.getDurationSeconds() > 0d) {
      return asset.getDurationSeconds();
    }
    return videoMetadataExtractor.extract(sourcePath).durationSeconds();
  }

  private boolean hasAudioTrack(Path sourcePath) {
    List<String> command =
        List.of(
            "ffprobe",
            "-v",
            "error",
            "-select_streams",
            "a",
            "-show_entries",
            "stream=index",
            "-of",
            "csv=p=0",
            sourcePath.toAbsolutePath().toString());
    Process process;
    try {
      process = new ProcessBuilder(command).start();
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to inspect the brand outro audio tracks", exception);
    }

    String stdout;
    String stderr;
    try {
      stdout = readAll(process.getInputStream());
      stderr = readAll(process.getErrorStream());
      if (!process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new VideoRenderException("ffprobe timed out while inspecting the brand outro");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new VideoRenderException("ffprobe was interrupted while inspecting the brand outro", exception);
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to read ffprobe output for the brand outro", exception);
    }

    if (process.exitValue() != 0) {
      String message = stderr.isBlank() ? "Unable to inspect the brand outro audio tracks" : stderr.trim();
      throw new VideoRenderException(message);
    }
    return !stdout.isBlank();
  }

  private String readAll(InputStream inputStream) throws IOException {
    try (inputStream) {
      return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private Path createWorkingDirectory(Long projectId) {
    Path root = ensureDirectory(renderProperties.getWorkingDirectory(), "FFmpeg working");
    try {
      return Files.createTempDirectory(root, "project-" + projectId + "-");
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to create a temporary FFmpeg working directory", exception);
    }
  }

  private Path ensureDirectory(Path directory, String purpose) {
    if (directory == null) {
      throw new VideoRenderException("The " + purpose + " directory is not configured");
    }

    try {
      Files.createDirectories(directory);
      return directory;
    } catch (IOException exception) {
      throw new VideoRenderException("Unable to create the " + purpose + " directory", exception);
    }
  }

  private String buildOutputFileName(VideoProject project, double durationSeconds) {
    String projectName = project.getProjectName() == null ? "project" : project.getProjectName();
    String safeProjectName =
        projectName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    if (safeProjectName.isBlank()) {
      safeProjectName = "project";
    }
    long timestamp = System.currentTimeMillis();
    long roundedDuration = Math.max(1L, Math.round(durationSeconds));
    return safeProjectName + "-" + project.getId() + "-" + roundedDuration + "s-" + timestamp + ".mp4";
  }

  private String formatSeconds(double value) {
    return String.format(Locale.ROOT, "%.3f", value);
  }

  private String escapeFilterPath(Path path) {
    return path.toString().replace('\\', '/').replace(":", "\\:").replace("'", "\\'")
        .replace("[", "\\[").replace("]", "\\]");
  }

  String xfadeOptions(TransitionType transitionType) {
    return switch (transitionType) {
      case CROSSFADE -> "transition=fade";
      case FADE -> "transition=fadeblack";
      case DISSOLVE -> "transition=dissolve";
      case WIPE_LEFT -> "transition=wipeleft";
      case WIPE_RIGHT -> "transition=wiperight";
      case SLIDE_LEFT -> "transition=slideleft";
      case SLIDE_RIGHT -> "transition=slideright";
      case ZOOM_IN -> "transition=zoomin";
      case ZOOM_OUT ->
          "transition=custom:expr='(1-P)*A+P*b0((X-W/2)*(1+0.18*(1-P))+W/2,(Y-H/2)*(1+0.18*(1-P))+H/2)'";
      case NONE -> throw new VideoRenderException("None is not an FFmpeg xfade transition");
    };
  }

  private String formatAssTimestamp(double value) {
    long totalCentiseconds = Math.max(0L, Math.round(value * 100d));
    long hours = totalCentiseconds / 360000;
    long minutes = (totalCentiseconds % 360000) / 6000;
    long seconds = (totalCentiseconds % 6000) / 100;
    long centiseconds = totalCentiseconds % 100;
    return String.format(Locale.ROOT, "%d:%02d:%02d.%02d", hours, minutes, seconds, centiseconds);
  }

  private String escapeAssText(String text) {
    if (text == null || text.isBlank()) {
      return "";
    }
    return text
        .replace("\\", "\\\\")
        .replace("{", "\\{")
        .replace("}", "\\}")
        .replace("\r", " ")
        .replace("\n", "\\N");
  }

  private String buildProcessError(String stage, Path source, String stderr) {
    String diagnostic =
        stderr == null || stderr.isBlank() ? "FFmpeg returned a non-zero exit code" : stderr.trim();
    LOGGER.error("FFmpeg {} step failed for {}: {}", stage, source, diagnostic);
    return "FFmpeg failed while " + stage + " the video";
  }

  private void deleteQuietly(Path path) {
    try {
      if (path != null) {
        Files.deleteIfExists(path);
      }
    } catch (IOException ignored) {
      // Best effort cleanup for partial or temporary files.
    }
  }

  private void deleteRecursively(Path directory) {
    if (directory == null || !Files.exists(directory)) {
      return;
    }

    try (Stream<Path> paths = Files.walk(directory)) {
      paths.sorted(Comparator.reverseOrder()).forEach(this::deleteQuietly);
    } catch (IOException exception) {
      LOGGER.warn("Unable to clean up temporary render directory {}", directory, exception);
    }
  }

  record RenderPlan(
      Long projectId,
      String projectName,
      Path narrationPath,
      double narrationDurationSeconds,
      List<RenderClip> clips,
      List<SubtitleSegment> subtitleSegments,
      RenderSubtitleStyle subtitleStyle,
      SubtitleDisplayMode subtitleDisplayMode,
      boolean subtitlesEnabled,
      TransitionType transitionType,
      double transitionDurationSeconds,
      double narrationVolumeGain,
      double originalAudioVolumeGain,
      boolean muteOriginalVideoAudio,
      RenderOutro outro) {

    VideoProject project() {
      VideoProject project = new VideoProject();
      project.setId(projectId);
      project.setProjectName(projectName);
      return project;
    }

    double backgroundTimelineDurationSeconds() {
      double total = clips.stream().mapToDouble(RenderClip::durationSeconds).sum();
      if (transitionType == TransitionType.NONE || clips.size() <= 1) {
        return total;
      }
      return Math.max(0d, total - (clips.size() - 1) * transitionDurationSeconds);
    }

    double finalDurationSeconds() {
      double duration = narrationDurationSeconds;
      if (outro != null) {
        duration += outro.durationSeconds();
      }
      return duration;
    }
  }

  record RenderClip(
      Path sourcePath,
      String originalFilename,
      double startOffsetSeconds,
      double durationSeconds,
      Integer sequenceOrder,
      boolean hasAudio) {}

  record RenderOutro(Path sourcePath, String originalFilename, double durationSeconds, boolean hasAudio) {}

  record RenderSubtitleStyle(
      String fontFamily, int fontSize, String textColor, String outlineColor, double outlineWidth,
      SubtitlePosition position, boolean bold, boolean backgroundEnabled, String backgroundColor,
      int backgroundOpacity) {
    static RenderSubtitleStyle defaults() {
      return new RenderSubtitleStyle("Arial", 48, "#FFFFFF", "#000000", 2d,
          SubtitlePosition.BOTTOM, false, false, "#000000", 65);
    }
    RenderSubtitleStyle withFont(String font) {
      return new RenderSubtitleStyle(font, fontSize, textColor, outlineColor, outlineWidth, position,
          bold, backgroundEnabled, backgroundColor, backgroundOpacity);
    }
  }
}
