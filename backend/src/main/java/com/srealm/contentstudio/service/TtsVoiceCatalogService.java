package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.TtsVoiceResponse;
import com.srealm.contentstudio.service.exception.TtsVoiceNotFoundException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TtsVoiceCatalogService {

  private final LocalTtsVoiceCatalogService localVoiceCatalogService;
  private final ElevenLabsVoiceCatalogService elevenLabsVoiceCatalogService;
  private final PiperVoiceCatalogService piperVoiceCatalogService;

  public TtsVoiceCatalogService(
      LocalTtsVoiceCatalogService localVoiceCatalogService,
      ElevenLabsVoiceCatalogService elevenLabsVoiceCatalogService,
      PiperVoiceCatalogService piperVoiceCatalogService) {
    this.localVoiceCatalogService = localVoiceCatalogService;
    this.elevenLabsVoiceCatalogService = elevenLabsVoiceCatalogService;
    this.piperVoiceCatalogService = piperVoiceCatalogService;
  }

  public List<TtsVoiceResponse> listVoices() {
    List<TtsVoiceResponse> voices = new ArrayList<>(localVoiceCatalogService.listVoices());
    voices.addAll(piperVoiceCatalogService.listVoices());
    voices.addAll(elevenLabsVoiceCatalogService.listVoices());
    return voices;
  }

  public TtsProvider resolveProvider(String voiceId) {
    if (piperVoiceCatalogService.hasVoice(voiceId)) {
      return TtsProvider.PIPER;
    }
    if (elevenLabsVoiceCatalogService.hasVoice(voiceId)) {
      return TtsProvider.ELEVENLABS;
    }
    if (localVoiceCatalogService.hasVoice(voiceId)) {
      return TtsProvider.LOCAL;
    }
    throw new TtsVoiceNotFoundException("Unknown TTS voice: " + voiceId);
  }
}
