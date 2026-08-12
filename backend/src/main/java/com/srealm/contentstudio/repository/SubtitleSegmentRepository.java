package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.SubtitleSegment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface SubtitleSegmentRepository extends JpaRepository<SubtitleSegment, Long> {

  List<SubtitleSegment> findAllByProjectIdOrderBySequenceOrderAsc(Long projectId);

  @Transactional
  void deleteAllByProjectId(Long projectId);

  long countByProjectId(Long projectId);
}
