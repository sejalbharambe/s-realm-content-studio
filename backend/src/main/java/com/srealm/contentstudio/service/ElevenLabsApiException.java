package com.srealm.contentstudio.service;

public class ElevenLabsApiException extends RuntimeException {

  private final int statusCode;

  public ElevenLabsApiException(int statusCode, String message) {
    super(message);
    this.statusCode = statusCode;
  }

  public int getStatusCode() {
    return statusCode;
  }
}
