package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklyBatchItemRepository extends JpaRepository<WeeklyBatchItem, Long> {
  List<WeeklyBatchItem> findAllByBatchIdOrderBySequenceOrderAsc(Long batchId);
  List<WeeklyBatchItem> findAllByBatchIdAndStatus(Long batchId, WeeklyBatchItemStatus status);
  long countByBatchIdAndStatus(Long batchId, WeeklyBatchItemStatus status);
}
