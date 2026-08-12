package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.SubtitleSegment;
import java.time.Instant;

public record SubtitleSegmentResponse(
    Long id,
    Long projectId,
    Integer sequenceOrder,
    String text,
    Double startTimeSeconds,
    Double endTimeSeconds,
    Instant createdAt) {

  public static SubtitleSegmentResponse from(SubtitleSegment segment) {
    return new SubtitleSegmentResponse(
        segment.getId(),
        segment.getProject().getId(),
        segment.getSequenceOrder(),
        segment.getText(),
        segment.getStartTimeSeconds(),
        segment.getEndTimeSeconds(),
        segment.getCreatedAt());
  }
}
