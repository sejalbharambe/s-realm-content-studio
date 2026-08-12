package com.srealm.contentstudio.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "video_projects")
public class VideoProject {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String projectName;

  @Column(name = "story_text", nullable = false, columnDefinition = "TEXT")
  private String storyText;

  @Enumerated(EnumType.STRING)
  private ProjectStatus status;

  @Enumerated(EnumType.STRING)
  private TransitionType transitionType;

  private Double transitionDurationSeconds;

  private Instant createdAt;

  private Instant updatedAt;

  @OneToOne(
      mappedBy = "project",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  private NarrationAudio narrationAudio;

  @OneToMany(
      mappedBy = "project",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  private List<VideoProjectBackground> backgrounds = new ArrayList<>();

  @OneToOne(
      mappedBy = "project",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  private ProjectMusicSettings musicSettings;

  @OneToOne(
      mappedBy = "project",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  private ProjectAudioSettings audioSettings;

  @OneToOne(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
  private SubtitleStyleSettings subtitleStyleSettings;

  @PrePersist
  void prePersist() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    updatedAt = now;
    if (status == null) {
      status = ProjectStatus.DRAFT;
    }
    if (transitionType == null) {
      transitionType = TransitionType.CROSSFADE;
    }
    if (transitionDurationSeconds == null || transitionDurationSeconds <= 0d) {
      transitionDurationSeconds = 0.4d;
    }
  }

  @PreUpdate
  void preUpdate() {
    updatedAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getProjectName() {
    return projectName;
  }

  public void setProjectName(String projectName) {
    this.projectName = projectName;
  }

  public String getStoryText() {
    return storyText;
  }

  public void setStoryText(String storyText) {
    this.storyText = storyText;
  }

  public ProjectStatus getStatus() {
    return status;
  }

  public void setStatus(ProjectStatus status) {
    this.status = status;
  }

  public TransitionType getTransitionType() {
    return transitionType;
  }

  public void setTransitionType(TransitionType transitionType) {
    this.transitionType = transitionType;
  }

  public Double getTransitionDurationSeconds() {
    return transitionDurationSeconds;
  }

  public void setTransitionDurationSeconds(Double transitionDurationSeconds) {
    this.transitionDurationSeconds = transitionDurationSeconds;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public NarrationAudio getNarrationAudio() {
    return narrationAudio;
  }

  public void setNarrationAudio(NarrationAudio narrationAudio) {
    this.narrationAudio = narrationAudio;
  }

  public List<VideoProjectBackground> getBackgrounds() {
    return backgrounds;
  }

  public void setBackgrounds(List<VideoProjectBackground> backgrounds) {
    this.backgrounds = backgrounds;
  }

  public ProjectMusicSettings getMusicSettings() {
    return musicSettings;
  }

  public void setMusicSettings(ProjectMusicSettings musicSettings) {
    this.musicSettings = musicSettings;
  }

  public ProjectAudioSettings getAudioSettings() { return audioSettings; }
  public void setAudioSettings(ProjectAudioSettings audioSettings) { this.audioSettings = audioSettings; }
  public SubtitleStyleSettings getSubtitleStyleSettings() { return subtitleStyleSettings; }
  public void setSubtitleStyleSettings(SubtitleStyleSettings value) { subtitleStyleSettings = value; }
}
