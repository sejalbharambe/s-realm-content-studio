package com.srealm.contentstudio.service;

import com.srealm.contentstudio.domain.VideoProject;

public interface TextToSpeechService {

  TextToSpeechGenerationResult generateNarration(VideoProject project, String selectedVoice);
}
