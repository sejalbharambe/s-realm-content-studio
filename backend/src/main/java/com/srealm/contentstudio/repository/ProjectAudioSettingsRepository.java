package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.ProjectAudioSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAudioSettingsRepository extends JpaRepository<ProjectAudioSettings, Long> {
  Optional<ProjectAudioSettings> findByProjectId(Long projectId);
}
