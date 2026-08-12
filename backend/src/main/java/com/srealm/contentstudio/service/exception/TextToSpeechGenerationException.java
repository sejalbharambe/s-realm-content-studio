package com.srealm.contentstudio.service.exception;

public class TextToSpeechGenerationException extends RuntimeException {

  public TextToSpeechGenerationException(String message) {
    super(message);
  }

  public TextToSpeechGenerationException(String message, Throwable cause) {
    super(message, cause);
  }
}
