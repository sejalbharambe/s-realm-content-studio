package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.BrandSettingsResponse;
import com.srealm.contentstudio.api.dto.BrandSettingsUpdateRequest;
import com.srealm.contentstudio.service.BrandSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brand-settings")
public class BrandSettingsController {

  private final BrandSettingsService brandSettingsService;

  public BrandSettingsController(BrandSettingsService brandSettingsService) {
    this.brandSettingsService = brandSettingsService;
  }

  @GetMapping
  public BrandSettingsResponse getBrandSettings() {
    return brandSettingsService.getBrandSettings();
  }

  @PutMapping
  public ResponseEntity<BrandSettingsResponse> updateBrandSettings(
      @Valid @RequestBody BrandSettingsUpdateRequest request) {
    return ResponseEntity.status(HttpStatus.OK).body(brandSettingsService.updateOutro(request));
  }

  @DeleteMapping("/outro")
  public BrandSettingsResponse clearOutro() {
    return brandSettingsService.clearOutro();
  }
}
