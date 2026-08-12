package com.srealm.contentstudio.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.srealm.contentstudio.domain.YoutubeMetadata;
import com.srealm.contentstudio.domain.YoutubeMetadataStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Transactional
class YoutubeMetadataRepositoryTest {

  @Autowired YoutubeMetadataRepository repository;

  @Test
  void persistsAndLoadsMetadataEntity() {
    YoutubeMetadata metadata = new YoutubeMetadata();
    metadata.setGeneratedVideoId(11L);
    metadata.setProjectId(22L);
    metadata.setBatchItemId(33L);
    metadata.setTitle("A Golden Feather Changed Everything");
    metadata.setDescription("A short story about courage and curiosity.");
    metadata.setHashtagsText("#ShortStory\n#StoryTime");
    metadata.setTagsText("short story\nstorytime");
    metadata.setCategoryId("24");
    metadata.setLanguage("en");
    metadata.setMadeForKids(false);
    metadata.setStatus(YoutubeMetadataStatus.GENERATED);

    YoutubeMetadata saved = repository.save(metadata);
    YoutubeMetadata loaded = repository.findById(saved.getId()).orElseThrow();

    assertThat(loaded.getGeneratedVideoId()).isEqualTo(11L);
    assertThat(loaded.getProjectId()).isEqualTo(22L);
    assertThat(loaded.getBatchItemId()).isEqualTo(33L);
    assertThat(loaded.getTitle()).contains("Golden Feather");
    assertThat(loaded.getDescription()).contains("courage");
    assertThat(loaded.getStatus()).isEqualTo(YoutubeMetadataStatus.GENERATED);
  }
}
