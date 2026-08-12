package com.srealm.contentstudio.service;

public interface ElevenLabsApiClient {

  byte[] generateSpeech(String voiceId, String text, String modelId, String outputFormat);
}
