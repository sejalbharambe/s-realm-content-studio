package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeneratedVideoRepository extends JpaRepository<GeneratedVideo, Long> {

  List<GeneratedVideo> findAllByOrderByCreatedAtDesc();

  List<GeneratedVideo> findAllByStatus(GeneratedVideoStatus status);
}
