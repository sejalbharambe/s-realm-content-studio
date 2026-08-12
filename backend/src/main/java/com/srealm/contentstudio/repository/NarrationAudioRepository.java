package com.srealm.contentstudio.repository;

import com.srealm.contentstudio.domain.NarrationAudio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NarrationAudioRepository extends JpaRepository<NarrationAudio, Long> {

  Optional<NarrationAudio> findByProjectId(Long projectId);
}
