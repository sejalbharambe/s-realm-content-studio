package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;

public class DevelopmentTextToSpeechService implements TextToSpeechService {

  private static final String MESSAGE = "Text-to-speech is not configured in this development environment";

  private final TtsProperties ttsProperties;

  public DevelopmentTextToSpeechService(TtsProperties ttsProperties) {
    this.ttsProperties = ttsProperties;
  }

  @Override
  public TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice) {
    if (!ttsProperties.isConfigured()) {
      return TextToSpeechGenerationResult.developmentState(MESSAGE, selectedVoice);
    }

    return TextToSpeechGenerationResult.developmentState(
        "No TTS provider implementation is connected yet", selectedVoice);
  }
}
