package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.ProjectMusicSettings;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMusicSettingsRepository extends JpaRepository<ProjectMusicSettings, Long> {
  Optional<ProjectMusicSettings> findByProjectId(Long projectId);
  List<ProjectMusicSettings> findAllByMusicAssetId(Long musicAssetId);
}
