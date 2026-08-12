package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "video_project_backgrounds")
public class VideoProjectBackground {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", nullable = false)
  private VideoProject project;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "video_asset_id", nullable = false)
  private VideoAsset videoAsset;

  @Column(name = "sequence_order", nullable = false)
  private Integer sequenceOrder;

  @Column(name = "start_offset_seconds", nullable = false)
  private Double startOffsetSeconds;

  @Column(name = "duration_seconds", nullable = false)
  private Double durationSeconds;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void prePersist() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public VideoProject getProject() {
    return project;
  }

  public void setProject(VideoProject project) {
    this.project = project;
  }

  public VideoAsset getVideoAsset() {
    return videoAsset;
  }

  public void setVideoAsset(VideoAsset videoAsset) {
    this.videoAsset = videoAsset;
  }

  public Integer getSequenceOrder() {
    return sequenceOrder;
  }

  public void setSequenceOrder(Integer sequenceOrder) {
    this.sequenceOrder = sequenceOrder;
  }

  public Double getStartOffsetSeconds() {
    return startOffsetSeconds;
  }

  public void setStartOffsetSeconds(Double startOffsetSeconds) {
    this.startOffsetSeconds = startOffsetSeconds;
  }

  public Double getDurationSeconds() {
    return durationSeconds;
  }

  public void setDurationSeconds(Double durationSeconds) {
    this.durationSeconds = durationSeconds;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
