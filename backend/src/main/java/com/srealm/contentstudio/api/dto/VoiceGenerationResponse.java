package com.srealm.contentstudio.api.dto;

public record VoiceGenerationResponse(
    String state, String message, String selectedVoice, NarrationAudioResponse narrationAudio) {}
