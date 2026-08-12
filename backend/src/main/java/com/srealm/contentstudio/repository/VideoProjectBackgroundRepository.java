package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.VideoProjectBackground;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface VideoProjectBackgroundRepository extends JpaRepository<VideoProjectBackground, Long> {

  @EntityGraph(attributePaths = "videoAsset")
  List<VideoProjectBackground> findAllByProjectIdOrderBySequenceOrderAsc(Long projectId);

  Optional<VideoProjectBackground> findByIdAndProjectId(Long id, Long projectId);

  void deleteAllByProjectId(Long projectId);

  long countByProjectId(Long projectId);
}
