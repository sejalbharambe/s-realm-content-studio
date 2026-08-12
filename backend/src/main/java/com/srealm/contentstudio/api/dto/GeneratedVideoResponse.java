package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import java.time.Instant;

public record GeneratedVideoResponse(
    Long id,
    Long projectId,
    String fileName,
    Double durationSeconds,
    Integer width,
    Integer height,
    Long fileSize,
    GeneratedVideoStatus status,
    Instant createdAt,
    String streamUrl,
    String downloadUrl,
    ProjectAudioSettingsResponse appliedAudio) {

  public static GeneratedVideoResponse from(GeneratedVideo video) {
    return new GeneratedVideoResponse(
        video.getId(),
        video.getProjectId(),
        video.getFileName(),
        video.getDurationSeconds(),
        video.getWidth(),
        video.getHeight(),
        video.getFileSize(),
        video.getStatus(),
        video.getCreatedAt(),
        "/api/generated-videos/" + video.getId() + "/stream",
        "/api/generated-videos/" + video.getId() + "/download",
        new ProjectAudioSettingsResponse(
            video.getProjectId(),
            video.getNarrationVolumePercent() == null ? 100 : video.getNarrationVolumePercent(),
            video.getOriginalVideoAudioVolumePercent() == null ? 15 : video.getOriginalVideoAudioVolumePercent(),
            Boolean.TRUE.equals(video.getMuteOriginalVideoAudio())));
  }
}
