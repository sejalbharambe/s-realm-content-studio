package com.srealm.contentstudio.domain;

public enum WeeklyBatchItemStatus {
  QUEUED,
  GENERATING_VOICE,
  PREPARING_BACKGROUNDS,
  GENERATING_SUBTITLES,
  RENDERING,
  COMPLETED,
  FAILED,
  CANCELLED
}
