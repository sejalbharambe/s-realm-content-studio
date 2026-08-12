package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.BrandSettingsResponse;
import com.srealm.contentstudio.api.dto.BrandSettingsUpdateRequest;
import com.srealm.contentstudio.domain.BrandSettings;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.repository.BrandSettingsRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.service.exception.VideoAssetNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BrandSettingsService {

  private final BrandSettingsRepository brandSettingsRepository;
  private final VideoAssetRepository videoAssetRepository;

  public BrandSettingsService(
      BrandSettingsRepository brandSettingsRepository, VideoAssetRepository videoAssetRepository) {
    this.brandSettingsRepository = brandSettingsRepository;
    this.videoAssetRepository = videoAssetRepository;
  }

  public BrandSettingsResponse getBrandSettings() {
    return BrandSettingsResponse.from(findOrCreate());
  }

  @Transactional
  public BrandSettingsResponse updateOutro(BrandSettingsUpdateRequest request) {
    BrandSettings settings = findOrCreate();
    if (request.outroAssetId() == null) {
      settings.setOutroAsset(null);
    } else {
      VideoAsset outroAsset =
          videoAssetRepository
              .findById(request.outroAssetId())
              .orElseThrow(
                  () ->
                      new VideoAssetNotFoundException(
                          "Video asset not found: " + request.outroAssetId()));
      settings.setOutroAsset(outroAsset);
    }
    return BrandSettingsResponse.from(brandSettingsRepository.save(settings));
  }

  @Transactional
  public BrandSettingsResponse clearOutro() {
    BrandSettings settings = findOrCreate();
    settings.setOutroAsset(null);
    return BrandSettingsResponse.from(brandSettingsRepository.save(settings));
  }

  public BrandSettings findOrCreate() {
    return brandSettingsRepository
        .findById(BrandSettings.SINGLETON_ID)
        .orElseGet(
            () -> {
              BrandSettings settings = new BrandSettings();
              settings.setId(BrandSettings.SINGLETON_ID);
              return brandSettingsRepository.save(settings);
            });
  }
}
