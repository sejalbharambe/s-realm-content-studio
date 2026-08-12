package com.srealm.contentstudio.service;

import java.nio.file.Path;

public interface VoicePreviewService {

  Path generatePreview(String voiceId);
}
