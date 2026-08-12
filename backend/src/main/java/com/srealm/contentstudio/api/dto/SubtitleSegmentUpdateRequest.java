package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SubtitleSegmentUpdateRequest(@NotNull Long id, @NotBlank String text) {}
