package com.srealm.contentstudio.service.exception;

public class MusicAssetProcessingException extends RuntimeException {
  public MusicAssetProcessingException(String message) { super(message); }
  public MusicAssetProcessingException(String message, Throwable cause) { super(message, cause); }
}
