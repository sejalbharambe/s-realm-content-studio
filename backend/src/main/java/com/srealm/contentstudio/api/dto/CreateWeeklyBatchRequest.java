package com.srealm.contentstudio.api.dto;

import com.srealm.contentstudio.domain.SubtitleDisplayMode;
import com.srealm.contentstudio.domain.SubtitlePosition;
import com.srealm.contentstudio.domain.TransitionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateWeeklyBatchRequest(
    @NotBlank String name,
    @NotNull LocalDate weekStartDate,
    @NotBlank String defaultVoice,
    @NotNull @Size(min = 1, max = 21) List<@Valid WeeklyBatchStoryRequest> stories,
    SubtitleDisplayMode subtitleDisplayMode,
    String subtitleFontFamily,
    @Min(24) @Max(96) Integer subtitleFontSize,
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String subtitleTextColor,
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String subtitleOutlineColor,
    @Min(0) @Max(8) Double subtitleOutlineWidth,
    SubtitlePosition subtitlePosition,
    Boolean subtitleBold,
    Boolean subtitleBackgroundEnabled,
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String subtitleBackgroundColor,
    @Min(0) @Max(100) Integer subtitleBackgroundOpacity,
    TransitionType transitionType,
    @Min(0) Double transitionDurationSeconds,
    @Min(0) @Max(150) Integer narrationVolumePercent,
    @Min(0) @Max(100) Integer originalAudioVolumePercent,
    Boolean muteOriginalAudio) {}
