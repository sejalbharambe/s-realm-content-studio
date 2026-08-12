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
@Table(name = "subtitle_segments")
public class SubtitleSegment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", nullable = false)
  private VideoProject project;

  @Column(name = "sequence_order", nullable = false)
  private Integer sequenceOrder;

  @Column(name = "text", nullable = false, columnDefinition = "text")
  private String text;

  @Column(name = "start_time_seconds", nullable = false)
  private Double startTimeSeconds;

  @Column(name = "end_time_seconds", nullable = false)
  private Double endTimeSeconds;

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

  public Integer getSequenceOrder() {
    return sequenceOrder;
  }

  public void setSequenceOrder(Integer sequenceOrder) {
    this.sequenceOrder = sequenceOrder;
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public Double getStartTimeSeconds() {
    return startTimeSeconds;
  }

  public void setStartTimeSeconds(Double startTimeSeconds) {
    this.startTimeSeconds = startTimeSeconds;
  }

  public Double getEndTimeSeconds() {
    return endTimeSeconds;
  }

  public void setEndTimeSeconds(Double endTimeSeconds) {
    this.endTimeSeconds = endTimeSeconds;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
