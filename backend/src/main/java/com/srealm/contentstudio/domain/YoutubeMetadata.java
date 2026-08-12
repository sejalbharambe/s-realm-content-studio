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

@Entity
@Table(name = "youtube_metadata")
public class YoutubeMetadata {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "generated_video_id", nullable = false, unique = true)
  private Long generatedVideoId;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @Column(name = "batch_item_id", nullable = false)
  private Long batchItemId;

  @Column(nullable = false, length = 100)
  private String title;

  @Column(name = "description", nullable = false, columnDefinition = "TEXT")
  private String description;

  @Column(name = "hashtags", nullable = false, columnDefinition = "TEXT")
  private String hashtagsText;

  @Column(name = "tags", nullable = false, columnDefinition = "TEXT")
  private String tagsText;

  @Column(name = "category_id", nullable = false)
  private String categoryId;

  @Column(nullable = false)
  private String language;

  @Column(name = "made_for_kids", nullable = false)
  private boolean madeForKids;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private YoutubeMetadataStatus status = YoutubeMetadataStatus.DRAFT;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void prePersist() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    updatedAt = now;
    if (status == null) {
      status = YoutubeMetadataStatus.DRAFT;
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

  public Long getGeneratedVideoId() {
    return generatedVideoId;
  }

  public void setGeneratedVideoId(Long generatedVideoId) {
    this.generatedVideoId = generatedVideoId;
  }

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public Long getBatchItemId() {
    return batchItemId;
  }

  public void setBatchItemId(Long batchItemId) {
    this.batchItemId = batchItemId;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getHashtagsText() {
    return hashtagsText;
  }

  public void setHashtagsText(String hashtagsText) {
    this.hashtagsText = hashtagsText;
  }

  public String getTagsText() {
    return tagsText;
  }

  public void setTagsText(String tagsText) {
    this.tagsText = tagsText;
  }

  public String getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(String categoryId) {
    this.categoryId = categoryId;
  }

  public String getLanguage() {
    return language;
  }

  public void setLanguage(String language) {
    this.language = language;
  }

  public boolean isMadeForKids() {
    return madeForKids;
  }

  public void setMadeForKids(boolean madeForKids) {
    this.madeForKids = madeForKids;
  }

  public YoutubeMetadataStatus getStatus() {
    return status;
  }

  public void setStatus(YoutubeMetadataStatus status) {
    this.status = status;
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
}
