package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "weekly_batch_items")
public class WeeklyBatchItem {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "batch_id", nullable = false) private WeeklyBatch batch;
  @OneToOne(fetch = FetchType.EAGER) @JoinColumn(name = "project_id", nullable = false, unique = true) private VideoProject project;
  @Column(name = "sequence_order", nullable = false) private int sequenceOrder;
  @Column(name = "production_day", nullable = false) private int productionDay;
  @Column(name = "daily_slot", nullable = false) private int dailySlot;
  @Column(name = "voice_override") private String voiceOverride;
  @Column(name = "selected_voice", nullable = false) private String selectedVoice;
  @Enumerated(EnumType.STRING) @Column(nullable = false) private WeeklyBatchItemStatus status;
  @Column(name = "failure_reason", length = 500) private String failureReason;
  @Column(name = "generated_video_id") private Long generatedVideoId;
  @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
  @Column(name = "updated_at", nullable = false) private Instant updatedAt;
  @PrePersist void prePersist() { Instant now = Instant.now(); createdAt = now; updatedAt = now; if (status == null) status = WeeklyBatchItemStatus.QUEUED; }
  @PreUpdate void preUpdate() { updatedAt = Instant.now(); }
  public Long getId() { return id; }
  public void setId(Long value) { id = value; }
  public WeeklyBatch getBatch() { return batch; } public void setBatch(WeeklyBatch value) { batch = value; }
  public VideoProject getProject() { return project; } public void setProject(VideoProject value) { project = value; }
  public int getSequenceOrder() { return sequenceOrder; } public void setSequenceOrder(int value) { sequenceOrder = value; }
  public int getProductionDay() { return productionDay; } public void setProductionDay(int value) { productionDay = value; }
  public int getDailySlot() { return dailySlot; } public void setDailySlot(int value) { dailySlot = value; }
  public String getVoiceOverride() { return voiceOverride; } public void setVoiceOverride(String value) { voiceOverride = value; }
  public String getSelectedVoice() { return selectedVoice; } public void setSelectedVoice(String value) { selectedVoice = value; }
  public WeeklyBatchItemStatus getStatus() { return status; } public void setStatus(WeeklyBatchItemStatus value) { status = value; }
  public String getFailureReason() { return failureReason; } public void setFailureReason(String value) { failureReason = value; }
  public Long getGeneratedVideoId() { return generatedVideoId; } public void setGeneratedVideoId(Long value) { generatedVideoId = value; }
  public Instant getCreatedAt() { return createdAt; } public Instant getUpdatedAt() { return updatedAt; }
}
