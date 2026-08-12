package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.MusicAsset;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MusicAssetRepository extends JpaRepository<MusicAsset, Long> {
  List<MusicAsset> findAllByOrderByCreatedAtDesc();
}
