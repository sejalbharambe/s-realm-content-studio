package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.TextToSpeechUnavailableException;
import org.junit.jupiter.api.Test;

class HttpElevenLabsApiClientTest {

  @Test
  void rejectsMissingApiKeyBeforeMakingAnHttpRequest() {
    ElevenLabsProperties properties = new ElevenLabsProperties();
    properties.setApiKey("");
    HttpElevenLabsApiClient client = new HttpElevenLabsApiClient(properties, new ObjectMapper());

    assertThatThrownBy(
            () -> client.generateSpeech("O4NKp88bb2JkAnrCbwQt", "Hello", "eleven_multilingual_v2", "mp3_44100_128"))
        .isInstanceOf(TextToSpeechUnavailableException.class)
        .hasMessageContaining("API key is not configured");
  }
}
