package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.SubtitleStyleSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubtitleStyleSettingsRepository extends JpaRepository<SubtitleStyleSettings, Long> {
  Optional<SubtitleStyleSettings> findByProjectId(Long projectId);
}
