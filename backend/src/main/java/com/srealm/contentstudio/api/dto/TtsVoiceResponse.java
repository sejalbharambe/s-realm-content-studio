package com.srealm.contentstudio.api.dto;

public record TtsVoiceResponse(
    String id,
    String displayName,
    String gender,
    String language,
    String provider,
    String quality,
    boolean previewAvailable) {}
