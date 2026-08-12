package com.srealm.contentstudio.service.exception;

public class YoutubeChannelLookupException extends YoutubePublishingException {

  private final String issue;
  private final int httpStatus;
  private final String googleReason;

  public YoutubeChannelLookupException(
      String issue, String message, int httpStatus, String googleReason) {
    super(message);
    this.issue = issue;
    this.httpStatus = httpStatus;
    this.googleReason = googleReason;
  }

  public YoutubeChannelLookupException(
      String issue, String message, int httpStatus, String googleReason, Throwable cause) {
    super(message, cause);
    this.issue = issue;
    this.httpStatus = httpStatus;
    this.googleReason = googleReason;
  }

  public String issue() {
    return issue;
  }

  public int httpStatus() {
    return httpStatus;
  }

  public String googleReason() {
    return googleReason;
  }
}
