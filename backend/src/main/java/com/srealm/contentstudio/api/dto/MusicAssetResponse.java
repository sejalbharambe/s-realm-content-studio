package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.MusicAsset;
import java.time.Instant;

public record MusicAssetResponse(
    Long id,
    String originalFilename,
    String storedFilename,
    String fileType,
    String format,
    long fileSize,
    double durationSeconds,
    Instant createdAt,
    String streamUrl) {

  public static MusicAssetResponse from(MusicAsset asset) {
    return new MusicAssetResponse(
        asset.getId(), asset.getOriginalFilename(), asset.getStoredFilename(), asset.getFileType(),
        asset.getFormat(), asset.getFileSize(), asset.getDurationSeconds(), asset.getCreatedAt(),
        "/api/music/" + asset.getId() + "/stream");
  }
}
