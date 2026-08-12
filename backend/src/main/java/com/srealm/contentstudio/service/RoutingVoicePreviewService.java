package com.srealm.contentstudio.service;

import java.nio.file.Path;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class RoutingVoicePreviewService implements VoicePreviewService {

  private final LocalVoicePreviewService localVoicePreviewService;
  private final ElevenLabsVoicePreviewService elevenLabsVoicePreviewService;
  private final PiperVoicePreviewService piperVoicePreviewService;
  private final TtsVoiceCatalogService voiceCatalogService;

  public RoutingVoicePreviewService(
      LocalVoicePreviewService localVoicePreviewService,
      ElevenLabsVoicePreviewService elevenLabsVoicePreviewService,
      PiperVoicePreviewService piperVoicePreviewService,
      TtsVoiceCatalogService voiceCatalogService) {
    this.localVoicePreviewService = localVoicePreviewService;
    this.elevenLabsVoicePreviewService = elevenLabsVoicePreviewService;
    this.piperVoicePreviewService = piperVoicePreviewService;
    this.voiceCatalogService = voiceCatalogService;
  }

  @Override
  public Path generatePreview(String voiceId) {
    return switch (voiceCatalogService.resolveProvider(voiceId)) {
      case LOCAL -> localVoicePreviewService.generatePreview(voiceId);
      case ELEVENLABS -> elevenLabsVoicePreviewService.generatePreview(voiceId);
      case PIPER -> piperVoicePreviewService.generatePreview(voiceId);
    };
  }
}
