package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.ProjectAudioSettings;

public record ProjectAudioSettingsResponse(
    Long projectId,
    int narrationVolumePercent,
    int originalVideoAudioVolumePercent,
    boolean muteOriginalVideoAudio) {

  public static ProjectAudioSettingsResponse defaults(Long projectId) {
    return new ProjectAudioSettingsResponse(
        projectId,
        ProjectAudioSettings.DEFAULT_NARRATION_VOLUME_PERCENT,
        ProjectAudioSettings.DEFAULT_ORIGINAL_VIDEO_AUDIO_VOLUME_PERCENT,
        false);
  }

  public static ProjectAudioSettingsResponse from(ProjectAudioSettings settings) {
    return new ProjectAudioSettingsResponse(
        settings.getProject().getId(), settings.getNarrationVolumePercent(),
        settings.getOriginalVideoAudioVolumePercent(), settings.isMuteOriginalVideoAudio());
  }
}
