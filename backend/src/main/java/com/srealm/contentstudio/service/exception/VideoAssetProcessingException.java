package com.srealm.contentstudio.service.exception;

public class VideoAssetProcessingException extends RuntimeException {

  public VideoAssetProcessingException(String message) {
    super(message);
  }

  public VideoAssetProcessingException(String message, Throwable cause) {
    super(message, cause);
  }
}
