package com.srealm.contentstudio.service;

import java.nio.file.Path;

public record TextToSpeechGenerationResult(
    VoiceGenerationState state, String message, Path audioPath, String selectedVoice) {

  public static TextToSpeechGenerationResult developmentState(String message, String selectedVoice) {
    return new TextToSpeechGenerationResult(VoiceGenerationState.DEVELOPMENT_STATE, message, null, selectedVoice);
  }

  public static TextToSpeechGenerationResult ready(Path audioPath, String selectedVoice) {
    return new TextToSpeechGenerationResult(VoiceGenerationState.READY, null, audioPath, selectedVoice);
  }
}
