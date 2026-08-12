package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.TransitionType;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record WeeklyBatchResponse(
    Long id,
    String name,
    LocalDate weekStartDate,
    WeeklyBatchStatus status,
    int totalProjects,
    int completedProjects,
    int failedProjects,
    int cancelledProjects,
    int processingProjects,
    int queuedProjects,
    String defaultVoice,
    SubtitleDisplayMode subtitleDisplayMode,
    TransitionType transitionType,
    double transitionDurationSeconds,
    int narrationVolumePercent,
    int originalAudioVolumePercent,
    boolean muteOriginalAudio,
    Instant createdAt,
    Instant startedAt,
    Instant completedAt,
    List<WeeklyBatchItemResponse> items) {
  public static WeeklyBatchResponse from(WeeklyBatch batch, List<WeeklyBatchItemResponse> items) {
    int processing = (int) items.stream().filter(item -> switch (item.status()) {
      case GENERATING_VOICE, PREPARING_BACKGROUNDS, GENERATING_SUBTITLES, RENDERING -> true;
      default -> false;
    }).count();
    int queued = (int) items.stream().filter(item -> item.status() == com.srealm.contentstudio.domain.WeeklyBatchItemStatus.QUEUED).count();
    return new WeeklyBatchResponse(
        batch.getId(), batch.getName(), batch.getWeekStartDate(), batch.getStatus(),
        batch.getTotalProjects(), batch.getCompletedProjects(), batch.getFailedProjects(),
        batch.getCancelledProjects(), processing, queued, batch.getDefaultVoice(),
        batch.getSubtitleDisplayMode(), batch.getTransitionType(), batch.getTransitionDurationSeconds(),
        batch.getNarrationVolumePercent(), batch.getOriginalAudioVolumePercent(),
        batch.isMuteOriginalAudio(), batch.getCreatedAt(), batch.getStartedAt(),
        batch.getCompletedAt(), items);
  }
}
