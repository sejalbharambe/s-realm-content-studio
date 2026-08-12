package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.WeeklyBatch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklyBatchRepository extends JpaRepository<WeeklyBatch, Long> {
  List<WeeklyBatch> findAllByOrderByWeekStartDateDescCreatedAtDesc();
}
