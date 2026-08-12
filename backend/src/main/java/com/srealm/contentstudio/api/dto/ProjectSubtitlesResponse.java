package com.srealm.contentstudio.api.dto;

import java.util.List;

public record ProjectSubtitlesResponse(
    Long projectId,
    Double narrationDurationSeconds,
    Double totalDurationSeconds,
    List<SubtitleSegmentResponse> subtitles) {}
