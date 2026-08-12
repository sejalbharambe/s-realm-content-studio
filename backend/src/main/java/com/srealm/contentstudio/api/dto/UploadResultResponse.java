package com.srealm.contentstudio.api.dto;

public record UploadResultResponse(String fileName, boolean success, VideoAssetResponse asset, String error) {

  public static UploadResultResponse success(String fileName, VideoAssetResponse asset) {
    return new UploadResultResponse(fileName, true, asset, null);
  }

  public static UploadResultResponse failure(String fileName, String error) {
    return new UploadResultResponse(fileName, false, null, error);
  }
}
