package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TtsControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void returnsPlayablePreviewAudioForAValidVoice() throws Exception {
    var result =
        mockMvc
            .perform(get("/api/tts/voices/kevin16/preview"))
            .andExpect(status().isOk())
            .andExpect(header().string(CONTENT_TYPE, "audio/wav"))
            .andReturn();

    assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
  }

  @Test
  void returnsLocalPiperAndElevenLabsVoices() throws Exception {
    mockMvc
        .perform(get("/api/tts/voices"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.provider == 'LOCAL')]").exists())
        .andExpect(jsonPath("$[?(@.provider == 'PIPER')]").exists())
        .andExpect(jsonPath("$[?(@.provider == 'ELEVENLABS')]").exists())
        .andExpect(jsonPath("$[?(@.provider == 'PIPER')]").value(hasSize(10)))
        .andExpect(jsonPath("$[0].previewAvailable").exists());
  }

  @Test
  void rejectsAnUnknownVoicePreview() throws Exception {
    mockMvc
        .perform(get("/api/tts/voices/missing-voice/preview"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TTS_VOICE_NOT_FOUND"))
        .andExpect(header().doesNotExist("Content-Disposition"));
  }
}
