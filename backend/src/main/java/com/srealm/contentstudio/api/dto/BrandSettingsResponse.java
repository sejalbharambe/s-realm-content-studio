package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.BrandSettings;
import java.time.Instant;

public record BrandSettingsResponse(Long id, Instant updatedAt, VideoAssetResponse outroAsset) {

  public static BrandSettingsResponse from(BrandSettings settings) {
    return new BrandSettingsResponse(
        settings.getId(),
        settings.getUpdatedAt(),
        settings.getOutroAsset() == null ? null : VideoAssetResponse.from(settings.getOutroAsset()));
  }
}
