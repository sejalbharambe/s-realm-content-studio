package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.VideoProject;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoProjectRepository extends JpaRepository<VideoProject, Long> {

  List<VideoProject> findAllByOrderByCreatedAtDesc();
}
