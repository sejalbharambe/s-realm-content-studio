package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "project_music_settings")
public class ProjectMusicSettings {

  public static final int DEFAULT_VOLUME_PERCENT = 15;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false, unique = true)
  private VideoProject project;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "music_asset_id")
  private MusicAsset musicAsset;

  @Column(nullable = false)
  private int volumePercent = DEFAULT_VOLUME_PERCENT;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public VideoProject getProject() { return project; }
  public void setProject(VideoProject project) { this.project = project; }
  public MusicAsset getMusicAsset() { return musicAsset; }
  public void setMusicAsset(MusicAsset musicAsset) { this.musicAsset = musicAsset; }
  public int getVolumePercent() { return volumePercent; }
  public void setVolumePercent(int volumePercent) { this.volumePercent = volumePercent; }
}
