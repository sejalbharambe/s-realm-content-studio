package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.srealm.contentstudio.domain.VideoProject;
import org.junit.jupiter.api.Test;

class DevelopmentTextToSpeechServiceTest {

  @Test
  void returnsDevelopmentStateWhenProviderIsNotConfigured() {
    TtsProperties properties = new TtsProperties();
    DevelopmentTextToSpeechService service = new DevelopmentTextToSpeechService(properties);

    TextToSpeechGenerationResult result =
        service.generateNarration(new VideoProject(), "female-soft");

    assertThat(result.state()).isEqualTo(VoiceGenerationState.DEVELOPMENT_STATE);
    assertThat(result.message()).contains("development environment");
    assertThat(result.audioPath()).isNull();
    assertThat(result.selectedVoice()).isEqualTo("female-soft");
  }
}
