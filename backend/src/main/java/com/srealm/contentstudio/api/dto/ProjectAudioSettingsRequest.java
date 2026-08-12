package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ProjectAudioSettingsRequest(
    @NotNull @Min(0) @Max(150) Integer narrationVolumePercent,
    @NotNull @Min(0) @Max(100) Integer originalVideoAudioVolumePercent,
    boolean muteOriginalVideoAudio) {}
