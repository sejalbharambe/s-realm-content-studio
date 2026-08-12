package com.srealm.contentstudio.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "project_audio_settings")
public class ProjectAudioSettings {

  public static final int DEFAULT_NARRATION_VOLUME_PERCENT = 100;
  public static final int DEFAULT_ORIGINAL_VIDEO_AUDIO_VOLUME_PERCENT = 15;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false, unique = true)
  private VideoProject project;

  private int narrationVolumePercent = DEFAULT_NARRATION_VOLUME_PERCENT;
  private int originalVideoAudioVolumePercent = DEFAULT_ORIGINAL_VIDEO_AUDIO_VOLUME_PERCENT;
  private boolean muteOriginalVideoAudio;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public VideoProject getProject() { return project; }
  public void setProject(VideoProject project) { this.project = project; }
  public int getNarrationVolumePercent() { return narrationVolumePercent; }
  public void setNarrationVolumePercent(int value) { this.narrationVolumePercent = value; }
  public int getOriginalVideoAudioVolumePercent() { return originalVideoAudioVolumePercent; }
  public void setOriginalVideoAudioVolumePercent(int value) { this.originalVideoAudioVolumePercent = value; }
  public boolean isMuteOriginalVideoAudio() { return muteOriginalVideoAudio; }
  public void setMuteOriginalVideoAudio(boolean value) { this.muteOriginalVideoAudio = value; }
}
