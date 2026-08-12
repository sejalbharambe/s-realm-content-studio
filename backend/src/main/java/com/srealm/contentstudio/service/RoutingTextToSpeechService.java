package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class RoutingTextToSpeechService implements TextToSpeechService {

  private final LocalTextToSpeechService localTextToSpeechService;
  private final ElevenLabsTextToSpeechService elevenLabsTextToSpeechService;
  private final PiperTextToSpeechService piperTextToSpeechService;
  private final TtsVoiceCatalogService voiceCatalogService;

  public RoutingTextToSpeechService(
      LocalTextToSpeechService localTextToSpeechService,
      ElevenLabsTextToSpeechService elevenLabsTextToSpeechService,
      PiperTextToSpeechService piperTextToSpeechService,
      TtsVoiceCatalogService voiceCatalogService) {
    this.localTextToSpeechService = localTextToSpeechService;
    this.elevenLabsTextToSpeechService = elevenLabsTextToSpeechService;
    this.piperTextToSpeechService = piperTextToSpeechService;
    this.voiceCatalogService = voiceCatalogService;
  }

  @Override
  public TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice) {
    return switch (voiceCatalogService.resolveProvider(selectedVoice)) {
      case LOCAL -> localTextToSpeechService.generateNarration(project, selectedVoice);
      case ELEVENLABS -> elevenLabsTextToSpeechService.generateNarration(project, selectedVoice);
      case PIPER -> piperTextToSpeechService.generateNarration(project, selectedVoice);
    };
  }
}
