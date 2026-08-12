package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;

public record WeeklyBatchItemResponse(
    Long id,
    Long projectId,
    String projectName,
    String storyText,
    int sequenceOrder,
    int productionDay,
    int dailySlot,
    String voiceOverride,
    String selectedVoice,
    WeeklyBatchItemStatus status,
    String failureReason,
    Long generatedVideoId) {
  public static WeeklyBatchItemResponse from(WeeklyBatchItem item) {
    return new WeeklyBatchItemResponse(
        item.getId(), item.getProject().getId(), item.getProject().getProjectName(),
        item.getProject().getStoryText(), item.getSequenceOrder(), item.getProductionDay(),
        item.getDailySlot(), item.getVoiceOverride(), item.getSelectedVoice(), item.getStatus(),
        item.getFailureReason(), item.getGeneratedVideoId());
  }
}
