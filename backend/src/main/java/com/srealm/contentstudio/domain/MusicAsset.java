package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "music_assets")
public class MusicAsset {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String originalFilename;

  @Column(nullable = false, unique = true)
  private String storedFilename;

  @Column(nullable = false, unique = true, length = 1024)
  private String storedPath;

  @Column(nullable = false)
  private String fileType;

  @Column(nullable = false)
  private String format;

  @Column(nullable = false)
  private long fileSize;

  @Column(nullable = false)
  private double durationSeconds;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @PrePersist
  void prePersist() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getOriginalFilename() { return originalFilename; }
  public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
  public String getStoredFilename() { return storedFilename; }
  public void setStoredFilename(String storedFilename) { this.storedFilename = storedFilename; }
  public String getStoredPath() { return storedPath; }
  public void setStoredPath(String storedPath) { this.storedPath = storedPath; }
  public String getFileType() { return fileType; }
  public void setFileType(String fileType) { this.fileType = fileType; }
  public String getFormat() { return format; }
  public void setFormat(String format) { this.format = format; }
  public long getFileSize() { return fileSize; }
  public void setFileSize(long fileSize) { this.fileSize = fileSize; }
  public double getDurationSeconds() { return durationSeconds; }
  public void setDurationSeconds(double durationSeconds) { this.durationSeconds = durationSeconds; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
