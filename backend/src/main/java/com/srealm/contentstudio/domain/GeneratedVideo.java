package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "generated_videos")
public class GeneratedVideo {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @Column(name = "file_path", nullable = false, length = 1024)
  private String filePath;

  @Column(name = "file_name", nullable = false)
  private String fileName;

  @Column(name = "duration_seconds")
  private Double durationSeconds;

  private Integer width;

  private Integer height;

  @Column(name = "file_size")
  private Long fileSize;

  @Column(name = "narration_volume_percent")
  private Integer narrationVolumePercent;

  @Column(name = "original_video_audio_volume_percent")
  private Integer originalVideoAudioVolumePercent;

  @Column(name = "mute_original_video_audio")
  private Boolean muteOriginalVideoAudio;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false)
  private GeneratedVideoStatus status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void prePersist() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
    if (narrationVolumePercent == null) narrationVolumePercent = 100;
    if (originalVideoAudioVolumePercent == null) originalVideoAudioVolumePercent = 15;
    if (muteOriginalVideoAudio == null) muteOriginalVideoAudio = false;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public String getFilePath() {
    return filePath;
  }

  public void setFilePath(String filePath) {
    this.filePath = filePath;
  }

  public String getFileName() {
    return fileName;
  }

  public void setFileName(String fileName) {
    this.fileName = fileName;
  }

  public Double getDurationSeconds() {
    return durationSeconds;
  }

  public void setDurationSeconds(Double durationSeconds) {
    this.durationSeconds = durationSeconds;
  }

  public Integer getWidth() {
    return width;
  }

  public void setWidth(Integer width) {
    this.width = width;
  }

  public Integer getHeight() {
    return height;
  }

  public void setHeight(Integer height) {
    this.height = height;
  }

  public Long getFileSize() {
    return fileSize;
  }

  public Integer getNarrationVolumePercent() { return narrationVolumePercent; }
  public void setNarrationVolumePercent(Integer value) { narrationVolumePercent = value; }
  public Integer getOriginalVideoAudioVolumePercent() { return originalVideoAudioVolumePercent; }
  public void setOriginalVideoAudioVolumePercent(Integer value) { originalVideoAudioVolumePercent = value; }
  public Boolean getMuteOriginalVideoAudio() { return muteOriginalVideoAudio; }
  public void setMuteOriginalVideoAudio(Boolean value) { muteOriginalVideoAudio = value; }

  public void setFileSize(Long fileSize) {
    this.fileSize = fileSize;
  }

  public GeneratedVideoStatus getStatus() {
    return status;
  }

  public void setStatus(GeneratedVideoStatus status) {
    this.status = status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
