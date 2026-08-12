package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.YoutubeScheduleResponse;
import java.util.List;

public interface YoutubeVideoUploadService {
  YoutubeScheduleResponse uploadOne(Long batchId, Long scheduleId);
  List<YoutubeScheduleResponse> uploadWeek(Long batchId);
  List<YoutubeScheduleResponse> retryFailed(Long batchId);
  List<YoutubeScheduleResponse> refreshStatus(Long batchId);
}
