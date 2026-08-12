package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.UploadResultResponse;
import com.srealm.contentstudio.api.dto.VideoAssetResponse;
import com.srealm.contentstudio.service.VideoAssetService;
import java.nio.file.Path;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/assets")
public class AssetController {

  private final VideoAssetService videoAssetService;

  public AssetController(VideoAssetService videoAssetService) {
    this.videoAssetService = videoAssetService;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<UploadResultResponse> upload(@RequestParam("file") MultipartFile file) {
    VideoAssetResponse asset = videoAssetService.uploadAsset(file);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(UploadResultResponse.success(asset.originalFilename(), asset));
  }

  @GetMapping
  public List<VideoAssetResponse> listAssets() {
    return videoAssetService.listAssets();
  }

  @GetMapping("/{id}")
  public VideoAssetResponse getAsset(@PathVariable Long id) {
    return videoAssetService.getAsset(id);
  }

  @GetMapping("/{id}/file")
  public ResponseEntity<Resource> getAssetFile(@PathVariable Long id) {
    VideoAssetResponse asset = videoAssetService.getAsset(id);
    Path storedPath = videoAssetService.resolveStoredPath(id);
    Resource resource = new FileSystemResource(storedPath);

    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(asset.originalFilename()).build().toString())
        .contentType(MediaType.parseMediaType(asset.fileType()))
        .body(resource);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteAsset(@PathVariable Long id) {
    videoAssetService.deleteAsset(id);
    return ResponseEntity.noContent().build();
  }
}
