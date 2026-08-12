package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.VideoAsset;
import java.time.Instant;

public record VideoAssetResponse(
    Long id,
    String originalFilename,
    String storedFilename,
    String fileType,
    long fileSize,
    Double durationSeconds,
    Integer width,
    Integer height,
    Instant createdAt,
    String previewUrl) {

  public static VideoAssetResponse from(VideoAsset asset) {
    return new VideoAssetResponse(
        asset.getId(),
        asset.getOriginalFilename(),
        asset.getStoredFilename(),
        asset.getFileType(),
        asset.getFileSize(),
        asset.getDurationSeconds(),
        asset.getWidth(),
        asset.getHeight(),
        asset.getCreatedAt(),
        "/api/assets/" + asset.getId() + "/file");
  }
}
