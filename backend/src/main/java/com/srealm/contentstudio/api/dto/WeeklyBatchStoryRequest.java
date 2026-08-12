package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;

public record WeeklyBatchStoryRequest(@NotBlank String text, String voiceOverride) {}
