package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "weekly_batches")
public class WeeklyBatch {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @Column(nullable = false) private String name;
  @Column(name = "week_start_date", nullable = false) private LocalDate weekStartDate;
  @Enumerated(EnumType.STRING) @Column(nullable = false) private WeeklyBatchStatus status;
  @Column(name = "total_projects", nullable = false) private int totalProjects;
  @Column(name = "completed_projects", nullable = false) private int completedProjects;
  @Column(name = "failed_projects", nullable = false) private int failedProjects;
  @Column(name = "cancelled_projects", nullable = false) private int cancelledProjects;
  @Column(name = "cancel_requested", nullable = false) private boolean cancelRequested;
  @Column(name = "default_voice", nullable = false) private String defaultVoice;
  @Enumerated(EnumType.STRING) @Column(name = "subtitle_display_mode", nullable = false)
  private SubtitleDisplayMode subtitleDisplayMode = SubtitleDisplayMode.SENTENCE;
  @Column(name = "subtitle_font_family", nullable = false) private String subtitleFontFamily = "Arial";
  @Column(name = "subtitle_font_size", nullable = false) private int subtitleFontSize = 48;
  @Column(name = "subtitle_text_color", nullable = false, length = 7) private String subtitleTextColor = "#FFFFFF";
  @Column(name = "subtitle_outline_color", nullable = false, length = 7) private String subtitleOutlineColor = "#000000";
  @Column(name = "subtitle_outline_width", nullable = false) private double subtitleOutlineWidth = 2d;
  @Enumerated(EnumType.STRING) @Column(name = "subtitle_position", nullable = false)
  private SubtitlePosition subtitlePosition = SubtitlePosition.BOTTOM;
  @Column(name = "subtitle_bold", nullable = false) private boolean subtitleBold;
  @Column(name = "subtitle_background_enabled", nullable = false) private boolean subtitleBackgroundEnabled;
  @Column(name = "subtitle_background_color", nullable = false, length = 7) private String subtitleBackgroundColor = "#000000";
  @Column(name = "subtitle_background_opacity", nullable = false) private int subtitleBackgroundOpacity = 65;
  @Enumerated(EnumType.STRING) @Column(name = "transition_type", nullable = false)
  private TransitionType transitionType = TransitionType.CROSSFADE;
  @Column(name = "transition_duration_seconds", nullable = false) private double transitionDurationSeconds = 0.4d;
  @Column(name = "narration_volume_percent", nullable = false) private int narrationVolumePercent = 100;
  @Column(name = "original_audio_volume_percent", nullable = false) private int originalAudioVolumePercent = 15;
  @Column(name = "mute_original_audio", nullable = false) private boolean muteOriginalAudio;
  @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
  @Column(name = "started_at") private Instant startedAt;
  @Column(name = "completed_at") private Instant completedAt;
  @Column(name = "updated_at", nullable = false) private Instant updatedAt;

  @PrePersist void prePersist() { Instant now = Instant.now(); createdAt = now; updatedAt = now; if (status == null) status = WeeklyBatchStatus.READY; }
  @PreUpdate void preUpdate() { updatedAt = Instant.now(); }
  public Long getId() { return id; }
  public void setId(Long value) { id = value; }
  public String getName() { return name; } public void setName(String value) { name = value; }
  public LocalDate getWeekStartDate() { return weekStartDate; } public void setWeekStartDate(LocalDate value) { weekStartDate = value; }
  public WeeklyBatchStatus getStatus() { return status; } public void setStatus(WeeklyBatchStatus value) { status = value; }
  public int getTotalProjects() { return totalProjects; } public void setTotalProjects(int value) { totalProjects = value; }
  public int getCompletedProjects() { return completedProjects; } public void setCompletedProjects(int value) { completedProjects = value; }
  public int getFailedProjects() { return failedProjects; } public void setFailedProjects(int value) { failedProjects = value; }
  public int getCancelledProjects() { return cancelledProjects; } public void setCancelledProjects(int value) { cancelledProjects = value; }
  public boolean isCancelRequested() { return cancelRequested; } public void setCancelRequested(boolean value) { cancelRequested = value; }
  public String getDefaultVoice() { return defaultVoice; } public void setDefaultVoice(String value) { defaultVoice = value; }
  public SubtitleDisplayMode getSubtitleDisplayMode() { return subtitleDisplayMode; } public void setSubtitleDisplayMode(SubtitleDisplayMode value) { subtitleDisplayMode = value; }
  public String getSubtitleFontFamily() { return subtitleFontFamily; } public void setSubtitleFontFamily(String value) { subtitleFontFamily = value; }
  public int getSubtitleFontSize() { return subtitleFontSize; } public void setSubtitleFontSize(int value) { subtitleFontSize = value; }
  public String getSubtitleTextColor() { return subtitleTextColor; } public void setSubtitleTextColor(String value) { subtitleTextColor = value; }
  public String getSubtitleOutlineColor() { return subtitleOutlineColor; } public void setSubtitleOutlineColor(String value) { subtitleOutlineColor = value; }
  public double getSubtitleOutlineWidth() { return subtitleOutlineWidth; } public void setSubtitleOutlineWidth(double value) { subtitleOutlineWidth = value; }
  public SubtitlePosition getSubtitlePosition() { return subtitlePosition; } public void setSubtitlePosition(SubtitlePosition value) { subtitlePosition = value; }
  public boolean isSubtitleBold() { return subtitleBold; } public void setSubtitleBold(boolean value) { subtitleBold = value; }
  public boolean isSubtitleBackgroundEnabled() { return subtitleBackgroundEnabled; } public void setSubtitleBackgroundEnabled(boolean value) { subtitleBackgroundEnabled = value; }
  public String getSubtitleBackgroundColor() { return subtitleBackgroundColor; } public void setSubtitleBackgroundColor(String value) { subtitleBackgroundColor = value; }
  public int getSubtitleBackgroundOpacity() { return subtitleBackgroundOpacity; } public void setSubtitleBackgroundOpacity(int value) { subtitleBackgroundOpacity = value; }
  public TransitionType getTransitionType() { return transitionType; } public void setTransitionType(TransitionType value) { transitionType = value; }
  public double getTransitionDurationSeconds() { return transitionDurationSeconds; } public void setTransitionDurationSeconds(double value) { transitionDurationSeconds = value; }
  public int getNarrationVolumePercent() { return narrationVolumePercent; } public void setNarrationVolumePercent(int value) { narrationVolumePercent = value; }
  public int getOriginalAudioVolumePercent() { return originalAudioVolumePercent; } public void setOriginalAudioVolumePercent(int value) { originalAudioVolumePercent = value; }
  public boolean isMuteOriginalAudio() { return muteOriginalAudio; } public void setMuteOriginalAudio(boolean value) { muteOriginalAudio = value; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getStartedAt() { return startedAt; } public void setStartedAt(Instant value) { startedAt = value; }
  public Instant getCompletedAt() { return completedAt; } public void setCompletedAt(Instant value) { completedAt = value; }
  public Instant getUpdatedAt() { return updatedAt; }
}
