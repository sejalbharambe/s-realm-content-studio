package com.srealm.contentstudio.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="youtube_publishing_schedules", uniqueConstraints=@UniqueConstraint(name="uk_youtube_schedule_batch_item", columnNames="batch_item_id"))
public class YoutubePublishingSchedule {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="weekly_batch_id", nullable=false) private WeeklyBatch weeklyBatch;
  @OneToOne(fetch=FetchType.EAGER) @JoinColumn(name="batch_item_id", nullable=false, unique=true) private WeeklyBatchItem batchItem;
  @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="generated_video_id", nullable=false) private GeneratedVideo generatedVideo;
  @Column(name="scheduled_at", nullable=false) private Instant scheduledAt;
  @Column(name="upload_started_at") private Instant uploadStartedAt;
  @Column(name="uploaded_at") private Instant uploadedAt;
  @Column(name="published_at") private Instant publishedAt;
  @Column(name="last_attempt_at") private Instant lastAttemptAt;
  @Column(name="upload_session_uri", length=2048) private String uploadSessionUri;
  @Column(name="upload_bytes_uploaded") private Long uploadBytesUploaded;
  @Column(name="upload_total_bytes") private Long uploadTotalBytes;
  @Column(nullable=false) private String timezone;
  @Enumerated(EnumType.STRING) @Column(nullable=false) private YoutubeScheduleStatus status=YoutubeScheduleStatus.READY;
  @Column(name="youtube_video_id") private String youtubeVideoId;
  @Column(name="failure_reason", length=500) private String failureReason;
  @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
  @Column(name="updated_at", nullable=false) private Instant updatedAt;
  @PrePersist void create(){Instant now=Instant.now();createdAt=now;updatedAt=now;} @PreUpdate void update(){updatedAt=Instant.now();}
  public Long getId(){return id;} public WeeklyBatch getWeeklyBatch(){return weeklyBatch;} public void setWeeklyBatch(WeeklyBatch v){weeklyBatch=v;}
  public WeeklyBatchItem getBatchItem(){return batchItem;} public void setBatchItem(WeeklyBatchItem v){batchItem=v;}
  public GeneratedVideo getGeneratedVideo(){return generatedVideo;} public void setGeneratedVideo(GeneratedVideo v){generatedVideo=v;}
  public Instant getScheduledAt(){return scheduledAt;} public void setScheduledAt(Instant v){scheduledAt=v;}
  public Instant getUploadStartedAt(){return uploadStartedAt;} public void setUploadStartedAt(Instant v){uploadStartedAt=v;}
  public Instant getUploadedAt(){return uploadedAt;} public void setUploadedAt(Instant v){uploadedAt=v;}
  public Instant getPublishedAt(){return publishedAt;} public void setPublishedAt(Instant v){publishedAt=v;}
  public Instant getLastAttemptAt(){return lastAttemptAt;} public void setLastAttemptAt(Instant v){lastAttemptAt=v;}
  public String getUploadSessionUri(){return uploadSessionUri;} public void setUploadSessionUri(String v){uploadSessionUri=v;}
  public Long getUploadBytesUploaded(){return uploadBytesUploaded;} public void setUploadBytesUploaded(Long v){uploadBytesUploaded=v;}
  public Long getUploadTotalBytes(){return uploadTotalBytes;} public void setUploadTotalBytes(Long v){uploadTotalBytes=v;}
  public String getTimezone(){return timezone;} public void setTimezone(String v){timezone=v;}
  public YoutubeScheduleStatus getStatus(){return status;} public void setStatus(YoutubeScheduleStatus v){status=v;}
  public String getYoutubeVideoId(){return youtubeVideoId;} public void setYoutubeVideoId(String v){youtubeVideoId=v;}
  public String getFailureReason(){return failureReason;} public void setFailureReason(String v){failureReason=v;}
  public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
