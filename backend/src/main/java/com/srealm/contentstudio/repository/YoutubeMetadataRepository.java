package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.YoutubeMetadata;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YoutubeMetadataRepository extends JpaRepository<YoutubeMetadata, Long> {
  Optional<YoutubeMetadata> findByGeneratedVideoId(Long generatedVideoId);

  List<YoutubeMetadata> findAllByBatchItemIdIn(Collection<Long> batchItemIds);
}
