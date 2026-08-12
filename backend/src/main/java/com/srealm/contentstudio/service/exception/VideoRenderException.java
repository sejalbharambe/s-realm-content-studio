package com.srealm.contentstudio.service.exception;

public class VideoRenderException extends RuntimeException {

  public VideoRenderException(String message) {
    super(message);
  }

  public VideoRenderException(String message, Throwable cause) {
    super(message, cause);
  }
}
