package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.MusicAssetResponse;
import com.srealm.contentstudio.service.MusicAssetService;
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
@RequestMapping("/api/music")
public class MusicController {
  private final MusicAssetService service;
  public MusicController(MusicAssetService service) { this.service = service; }

  @GetMapping
  public List<MusicAssetResponse> list() { return service.listAssets(); }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<MusicAssetResponse> upload(@RequestParam("file") MultipartFile file) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.uploadAsset(file));
  }

  @GetMapping("/{id}")
  public MusicAssetResponse get(@PathVariable Long id) { return service.getAsset(id); }

  @GetMapping("/{id}/stream")
  public ResponseEntity<Resource> stream(@PathVariable Long id) {
    MusicAssetResponse asset = service.getAsset(id);
    Path path = service.resolveStoredPath(id);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(asset.originalFilename()).build().toString())
        .contentType(MediaType.parseMediaType(asset.fileType()))
        .body(new FileSystemResource(path));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    service.deleteAsset(id);
    return ResponseEntity.noContent().build();
  }
}
