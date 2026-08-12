package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.NarrationAudio;
import java.time.Instant;

public record NarrationAudioResponse(
    Long id,
    Long projectId,
    Double durationSeconds,
    String format,
    String selectedVoice,
    Instant createdAt,
    String audioUrl) {

  public static NarrationAudioResponse from(NarrationAudio audio) {
    return new NarrationAudioResponse(
        audio.getId(),
        audio.getProject().getId(),
        audio.getDurationSeconds(),
        audio.getFormat(),
        audio.getSelectedVoice(),
        audio.getCreatedAt(),
        "/api/projects/" + audio.getProject().getId() + "/narration/audio");
  }
}
