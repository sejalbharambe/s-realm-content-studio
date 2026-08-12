package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectBackgroundIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private VideoProjectRepository projectRepository;

  @Autowired private VideoAssetRepository videoAssetRepository;

  @Autowired private NarrationAudioRepository narrationAudioRepository;

  @Autowired private VideoProjectBackgroundRepository backgroundRepository;

  @Test
  void autoSelectsDeterministicallyAndReachesTargetDuration() throws Exception {
    VideoProject project = createProject("Auto project", "A story for automatic background selection.", 24d);
    createAsset("zeta.mp4", "zeta.mp4", 7d);
    createAsset("alpha.mp4", "alpha.mp4", 10d);
    createAsset("middle.mp4", "middle.mp4", 8d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/backgrounds/auto"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds[0].videoAsset.originalFilename").value("alpha.mp4"))
        .andExpect(jsonPath("$.backgrounds[1].videoAsset.originalFilename").value("middle.mp4"))
        .andExpect(jsonPath("$.backgrounds[2].videoAsset.originalFilename").value("zeta.mp4"))
        .andExpect(jsonPath("$.totalDurationSeconds").value(25.0))
        .andExpect(jsonPath("$.usableDurationSeconds").value(24.0));
  }

  @Test
  void reusesAssetsWhenLibraryIsShorterThanNarration() throws Exception {
    VideoProject project = createProject("Reuse project", "A story that is longer than the library.", 30d);
    VideoAsset asset = createAsset("loop.mp4", "loop.mp4", 7d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/backgrounds/auto"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds.length()").value(5))
        .andExpect(jsonPath("$.backgrounds[0].videoAsset.id").value(asset.getId()))
        .andExpect(jsonPath("$.backgrounds[4].videoAsset.id").value(asset.getId()))
        .andExpect(jsonPath("$.totalDurationSeconds").value(35.0))
        .andExpect(jsonPath("$.usableDurationSeconds").value(30.0));
  }

  @Test
  void persistsSelectedBackgroundsAndReturnsThemInOrder() throws Exception {
    VideoProject project = createProject("Manual project", "A story for manual background selection.", 16d);
    VideoAsset first = createAsset("first.mp4", "first.mp4", 9d);
    VideoAsset second = createAsset("second.mp4", "second.mp4", 8d);

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/backgrounds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"videoAssetIds":[%d,%d]}
                    """
                        .formatted(first.getId(), second.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds.length()").value(2))
        .andExpect(jsonPath("$.backgrounds[0].sequenceOrder").value(1))
        .andExpect(jsonPath("$.backgrounds[1].sequenceOrder").value(2));

    mockMvc
        .perform(get("/api/projects/" + project.getId() + "/backgrounds"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds[0].videoAsset.originalFilename").value("first.mp4"))
        .andExpect(jsonPath("$.backgrounds[1].videoAsset.originalFilename").value("second.mp4"))
        .andExpect(jsonPath("$.totalDurationSeconds").value(17.0))
        .andExpect(jsonPath("$.usableDurationSeconds").value(16.0));

    assertThat(backgroundRepository.countByProjectId(project.getId())).isEqualTo(2);
    assertThat(projectRepository.findById(project.getId())).isPresent();
  }

  @Test
  void deletesBackgroundSelectionAndResequencesTheRemainingItems() throws Exception {
    VideoProject project = createProject("Delete project", "A story for deletion checks.", 18d);
    VideoAsset first = createAsset("first.mp4", "first.mp4", 8d);
    VideoAsset second = createAsset("second.mp4", "second.mp4", 10d);

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/backgrounds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"videoAssetIds":[%d,%d]}
                    """
                        .formatted(first.getId(), second.getId())))
        .andExpect(status().isOk());

    VideoProjectBackground backgroundToDelete =
        backgroundRepository.findAllByProjectIdOrderBySequenceOrderAsc(project.getId()).get(0);

    mockMvc
        .perform(
            delete(
                "/api/projects/%d/backgrounds/%d".formatted(project.getId(), backgroundToDelete.getId())))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/projects/" + project.getId() + "/backgrounds"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds.length()").value(1))
        .andExpect(jsonPath("$.backgrounds[0].sequenceOrder").value(1))
        .andExpect(jsonPath("$.backgrounds[0].videoAsset.originalFilename").value("second.mp4"));

    assertThat(backgroundRepository.countByProjectId(project.getId())).isEqualTo(1);
  }

  @Test
  void allowsDuplicateAssetsInTheSameProjectBackgroundSequence() throws Exception {
    VideoProject project = createProject("Duplicate project", "A story with repeated clips.", 20d);
    VideoAsset asset = createAsset("repeat.mp4", "repeat.mp4", 6d);

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/backgrounds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"videoAssetIds":[%d,%d,%d]}
                    """
                        .formatted(asset.getId(), asset.getId(), asset.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backgrounds.length()").value(3))
        .andExpect(jsonPath("$.backgrounds[0].videoAsset.id").value(asset.getId()))
        .andExpect(jsonPath("$.backgrounds[1].videoAsset.id").value(asset.getId()))
        .andExpect(jsonPath("$.backgrounds[2].videoAsset.id").value(asset.getId()));

    assertThat(backgroundRepository.countByProjectId(project.getId())).isEqualTo(3);
  }

  private VideoProject createProject(String name, String story, double narrationDurationSeconds) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText(story);
    project.setStatus(null);
    project = projectRepository.save(project);

    NarrationAudio narrationAudio = new NarrationAudio();
    narrationAudio.setProject(project);
    narrationAudio.setFilePath("/tmp/" + name.replace(' ', '_') + ".wav");
    narrationAudio.setDurationSeconds(narrationDurationSeconds);
    narrationAudio.setFormat("wav");
    narrationAudio.setSelectedVoice("female-soft");
    narrationAudioRepository.save(narrationAudio);

    return project;
  }

  private VideoAsset createAsset(String originalFilename, String storedFilename, double durationSeconds) {
    VideoAsset asset = new VideoAsset();
    asset.setOriginalFilename(originalFilename);
    asset.setStoredFilename(storedFilename);
    asset.setStoredPath("/tmp/" + storedFilename);
    asset.setFileType("video/mp4");
    asset.setFileSize(1024L);
    asset.setDurationSeconds(durationSeconds);
    asset.setWidth(1920);
    asset.setHeight(1080);
    return videoAssetRepository.save(asset);
  }
}
