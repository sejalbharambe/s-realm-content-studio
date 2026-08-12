package com.srealm.contentstudio.api.dto;

import java.util.List;

public record ProjectBackgroundsResponse(
    Long projectId,
    Double narrationDurationSeconds,
    Double targetDurationSeconds,
    Double totalDurationSeconds,
    Double usableDurationSeconds,
    List<VideoProjectBackgroundResponse> backgrounds) {}
