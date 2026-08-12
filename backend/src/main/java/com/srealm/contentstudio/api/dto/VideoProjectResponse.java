package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.VideoProject;
import java.time.Instant;

public record VideoProjectResponse(
    Long id,
    String projectName,
    String storyText,
    String status,
    String transitionType,
    Double transitionDurationSeconds,
    Instant createdAt,
    Instant updatedAt,
    NarrationAudioResponse narrationAudio,
    ProjectMusicSettingsResponse music,
    ProjectAudioSettingsResponse audio,
    SubtitleStyleSettingsResponse subtitleStyle) {

  public static VideoProjectResponse from(VideoProject project) {
    return new VideoProjectResponse(
        project.getId(),
        project.getProjectName(),
        project.getStoryText(),
        project.getStatus().name(),
        project.getTransitionType() == null ? null : project.getTransitionType().name(),
        project.getTransitionDurationSeconds(),
        project.getCreatedAt(),
        project.getUpdatedAt(),
        project.getNarrationAudio() == null
            ? null
            : NarrationAudioResponse.from(project.getNarrationAudio()),
        project.getMusicSettings() == null
            ? ProjectMusicSettingsResponse.none(project.getId())
            : ProjectMusicSettingsResponse.from(project.getMusicSettings()),
        project.getAudioSettings() == null
            ? ProjectAudioSettingsResponse.defaults(project.getId())
            : ProjectAudioSettingsResponse.from(project.getAudioSettings()),
        project.getSubtitleStyleSettings() == null
            ? SubtitleStyleSettingsResponse.defaults(project.getId())
            : SubtitleStyleSettingsResponse.from(project.getSubtitleStyleSettings()));
  }
}
