package com.srealm.contentstudio.repository;
import com.srealm.contentstudio.domain.YoutubePublishingSchedule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface YoutubePublishingScheduleRepository extends JpaRepository<YoutubePublishingSchedule,Long>{ List<YoutubePublishingSchedule> findAllByWeeklyBatchId(Long batchId); long countByWeeklyBatchId(Long batchId); }
