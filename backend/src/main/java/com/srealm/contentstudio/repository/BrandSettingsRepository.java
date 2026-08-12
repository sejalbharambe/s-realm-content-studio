package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.BrandSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface BrandSettingsRepository extends JpaRepository<BrandSettings, Long> {

  @EntityGraph(attributePaths = "outroAsset")
  Optional<BrandSettings> findById(Long id);

  Optional<BrandSettings> findFirstByOrderByUpdatedAtDesc();
}
