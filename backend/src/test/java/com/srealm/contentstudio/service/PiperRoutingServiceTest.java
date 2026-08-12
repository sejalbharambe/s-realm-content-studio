package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.srealm.contentstudio.domain.VideoProject;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PiperRoutingServiceTest {

  @Test
  void routesPiperNarrationOnlyToPiper() {
    LocalTextToSpeechService local = Mockito.mock(LocalTextToSpeechService.class);
    ElevenLabsTextToSpeechService elevenLabs = Mockito.mock(ElevenLabsTextToSpeechService.class);
    PiperTextToSpeechService piper = Mockito.mock(PiperTextToSpeechService.class);
    TtsVoiceCatalogService catalog = Mockito.mock(TtsVoiceCatalogService.class);
    VideoProject project = new VideoProject();
    TextToSpeechGenerationResult expected =
        TextToSpeechGenerationResult.ready(Path.of("narration.wav"), "piper:en_US-ryan-medium");
    when(catalog.resolveProvider("piper:en_US-ryan-medium")).thenReturn(TtsProvider.PIPER);
    when(piper.generateNarration(project, "piper:en_US-ryan-medium")).thenReturn(expected);

    RoutingTextToSpeechService routing =
        new RoutingTextToSpeechService(local, elevenLabs, piper, catalog);

    assertThat(routing.generateNarration(project, "piper:en_US-ryan-medium")).isEqualTo(expected);
    verify(piper).generateNarration(project, "piper:en_US-ryan-medium");
    Mockito.verifyNoInteractions(local, elevenLabs);
  }

  @Test
  void routesPiperPreviewOnlyToPiper() {
    LocalVoicePreviewService local = Mockito.mock(LocalVoicePreviewService.class);
    ElevenLabsVoicePreviewService elevenLabs = Mockito.mock(ElevenLabsVoicePreviewService.class);
    PiperVoicePreviewService piper = Mockito.mock(PiperVoicePreviewService.class);
    TtsVoiceCatalogService catalog = Mockito.mock(TtsVoiceCatalogService.class);
    Path expected = Path.of("preview.wav");
    when(catalog.resolveProvider("piper:en_US-amy-medium")).thenReturn(TtsProvider.PIPER);
    when(piper.generatePreview("piper:en_US-amy-medium")).thenReturn(expected);

    RoutingVoicePreviewService routing =
        new RoutingVoicePreviewService(local, elevenLabs, piper, catalog);

    assertThat(routing.generatePreview("piper:en_US-amy-medium")).isEqualTo(expected);
    verify(piper).generatePreview("piper:en_US-amy-medium");
    Mockito.verifyNoInteractions(local, elevenLabs);
  }
}
