package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.YoutubeMetadata;
import com.srealm.contentstudio.domain.YoutubeMetadataStatus;
import java.time.Instant;
import java.util.List;

public record YoutubeMetadataResponse(
    Long id,
    Long generatedVideoId,
    Long projectId,
    Long batchItemId,
    String title,
    String description,
    List<String> hashtags,
    List<String> tags,
    String categoryId,
    String language,
    boolean madeForKids,
    YoutubeMetadataStatus status,
    YoutubeMetadataQualityResponse quality,
    List<String> validationErrors,
    Instant createdAt,
    Instant updatedAt) {

  public static YoutubeMetadataResponse from(
      YoutubeMetadata metadata,
      YoutubeMetadataQualityResponse quality,
      List<String> validationErrors) {
    return new YoutubeMetadataResponse(
        metadata.getId(),
        metadata.getGeneratedVideoId(),
        metadata.getProjectId(),
        metadata.getBatchItemId(),
        metadata.getTitle(),
        metadata.getDescription(),
        split(metadata.getHashtagsText()),
        split(metadata.getTagsText()),
        metadata.getCategoryId(),
        metadata.getLanguage(),
        metadata.isMadeForKids(),
        metadata.getStatus(),
        quality,
        validationErrors,
        metadata.getCreatedAt(),
        metadata.getUpdatedAt());
  }

  public static List<String> split(String text) {
    if (text == null || text.isBlank()) {
      return List.of();
    }
    return text.lines().map(String::trim).filter(value -> !value.isBlank()).toList();
  }
}
