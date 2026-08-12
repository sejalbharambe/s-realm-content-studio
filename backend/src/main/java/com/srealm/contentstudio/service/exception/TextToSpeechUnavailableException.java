package com.srealm.contentstudio.service.exception;

public class TextToSpeechUnavailableException extends RuntimeException {

  public TextToSpeechUnavailableException(String message) {
    super(message);
  }

  public TextToSpeechUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
