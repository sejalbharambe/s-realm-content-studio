package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.ProjectMusicSettings;

public record ProjectMusicSettingsResponse(
    Long projectId, MusicAssetResponse musicAsset, int volumePercent) {

  public static ProjectMusicSettingsResponse none(Long projectId) {
    return new ProjectMusicSettingsResponse(
        projectId, null, ProjectMusicSettings.DEFAULT_VOLUME_PERCENT);
  }

  public static ProjectMusicSettingsResponse from(ProjectMusicSettings settings) {
    return new ProjectMusicSettingsResponse(
        settings.getProject().getId(),
        settings.getMusicAsset() == null ? null : MusicAssetResponse.from(settings.getMusicAsset()),
        settings.getVolumePercent());
  }
}
