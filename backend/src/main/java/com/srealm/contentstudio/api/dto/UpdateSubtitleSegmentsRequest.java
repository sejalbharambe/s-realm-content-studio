package com.srealm.contentstudio.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record UpdateSubtitleSegmentsRequest(@NotEmpty @Valid List<SubtitleSegmentUpdateRequest> subtitles) {}
