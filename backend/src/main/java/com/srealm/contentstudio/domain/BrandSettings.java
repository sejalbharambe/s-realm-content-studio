package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "brand_settings")
public class BrandSettings {

  public static final Long SINGLETON_ID = 1L;

  @Id
  private Long id = SINGLETON_ID;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "outro_asset_id")
  private VideoAsset outroAsset;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public VideoAsset getOutroAsset() {
    return outroAsset;
  }

  public void setOutroAsset(VideoAsset outroAsset) {
    this.outroAsset = outroAsset;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
