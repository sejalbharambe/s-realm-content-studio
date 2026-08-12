package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ProjectMusicSettingsRequest(
    Long musicAssetId,
    @NotNull(message = "Music volume is required")
        @Min(value = 0, message = "Music volume cannot be below 0%")
        @Max(value = 50, message = "Music volume cannot exceed 50%")
        Integer volumePercent) {}
