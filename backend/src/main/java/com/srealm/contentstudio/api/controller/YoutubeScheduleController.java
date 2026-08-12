package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.YoutubeScheduleEditRequest;
import com.srealm.contentstudio.api.dto.YoutubeScheduleResponse;
import com.srealm.contentstudio.service.YoutubeScheduleService;
import com.srealm.contentstudio.service.YoutubeVideoUploadService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weekly-batches/{batchId}/publishing")
public class YoutubeScheduleController {

  private final YoutubeScheduleService schedules;
  private final YoutubeVideoUploadService uploads;

  public YoutubeScheduleController(YoutubeScheduleService schedules, YoutubeVideoUploadService uploads) {
    this.schedules = schedules;
    this.uploads = uploads;
  }

  @GetMapping
  public List<YoutubeScheduleResponse> list(@PathVariable Long batchId) {
    return schedules.list(batchId);
  }

  @PostMapping
  public ResponseEntity<List<YoutubeScheduleResponse>> prepare(@PathVariable Long batchId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(schedules.prepare(batchId));
  }

  @PostMapping("/regenerate")
  public List<YoutubeScheduleResponse> regenerate(@PathVariable Long batchId) {
    return schedules.regenerate(batchId);
  }

  @PutMapping("/{scheduleId}")
  public YoutubeScheduleResponse edit(
      @PathVariable Long batchId,
      @PathVariable Long scheduleId,
      @Valid @RequestBody YoutubeScheduleEditRequest request) {
    return schedules.edit(batchId, scheduleId, request);
  }

  @PostMapping("/{scheduleId}/upload")
  public YoutubeScheduleResponse upload(@PathVariable Long batchId, @PathVariable Long scheduleId) {
    return uploads.uploadOne(batchId, scheduleId);
  }

  @PostMapping("/{scheduleId}/retry")
  public YoutubeScheduleResponse retry(@PathVariable Long batchId, @PathVariable Long scheduleId) {
    return uploads.uploadOne(batchId, scheduleId);
  }

  @PostMapping("/upload-week")
  public List<YoutubeScheduleResponse> uploadWeek(@PathVariable Long batchId) {
    return uploads.uploadWeek(batchId);
  }

  @PostMapping("/retry-failed-uploads")
  public List<YoutubeScheduleResponse> retryFailedUploads(@PathVariable Long batchId) {
    return uploads.retryFailed(batchId);
  }

  @PostMapping("/refresh-status")
  public List<YoutubeScheduleResponse> refreshStatus(@PathVariable Long batchId) {
    return uploads.refreshStatus(batchId);
  }
}
