package com.srealm.contentstudio.api.dto;

import jakarta.validation.constraints.NotBlank;

public record VoiceGenerationRequest(@NotBlank(message = "Select a voice") String selectedVoice) {}
