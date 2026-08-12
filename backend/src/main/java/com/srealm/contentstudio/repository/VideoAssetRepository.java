package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.VideoAsset;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoAssetRepository extends JpaRepository<VideoAsset, Long> {

  List<VideoAsset> findAllByOrderByCreatedAtDesc();

  Optional<VideoAsset> findByStoredFilename(String storedFilename);
}
