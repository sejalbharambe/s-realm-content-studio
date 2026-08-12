package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.VideoProjectBackground;
import java.time.Instant;

public record VideoProjectBackgroundResponse(
    Long id,
    Long projectId,
    Long videoAssetId,
    Integer sequenceOrder,
    Double startOffsetSeconds,
    Double durationSeconds,
    Instant createdAt,
    VideoAssetResponse videoAsset) {

  public static VideoProjectBackgroundResponse from(VideoProjectBackground background) {
    return new VideoProjectBackgroundResponse(
        background.getId(),
        background.getProject().getId(),
        background.getVideoAsset().getId(),
        background.getSequenceOrder(),
        background.getStartOffsetSeconds(),
        background.getDurationSeconds(),
        background.getCreatedAt(),
        VideoAssetResponse.from(background.getVideoAsset()));
  }
}
