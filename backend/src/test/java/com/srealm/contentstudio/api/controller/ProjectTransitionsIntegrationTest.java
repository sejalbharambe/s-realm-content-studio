package com.srealm.contentstudio.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.VideoAsset;
import com.srealm.contentstudio.domain.VideoProjectBackground;
import com.srealm.contentstudio.repository.VideoAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectBackgroundRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectTransitionsIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private VideoAssetRepository assetRepository;
  @Autowired private VideoProjectBackgroundRepository backgroundRepository;

  @ParameterizedTest
  @ValueSource(strings = {"CROSSFADE", "FADE", "DISSOLVE", "WIPE_LEFT", "WIPE_RIGHT", "SLIDE_LEFT", "SLIDE_RIGHT", "ZOOM_IN", "ZOOM_OUT"})
  void persistsEverySupportedFfmpegTransition(String transition) throws Exception {
    VideoProject project = createProject("Transition " + transition, "A transition catalog test.");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/transitions")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"transitionType\":\"" + transition + "\",\"transitionDurationSeconds\":0.4}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.transitionType").value(transition))
        .andExpect(jsonPath("$.transitionDurationSeconds").value(0.4));
  }

  @Test
  void persistsTransitionSettingsOnTheProject() throws Exception {
    VideoProject project = createProject("Transition project", "A story for transition persistence.");

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/transitions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"transitionType\":\"NONE\",\"transitionDurationSeconds\":null}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.transitionType").value("NONE"));

    mockMvc
        .perform(get("/api/projects/" + project.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.transitionType").value("NONE"));
  }

  @Test
  void rejectsInvalidCrossfadeDuration() throws Exception {
    VideoProject project = createProject("Invalid transition", "A story that rejects invalid transition values.");

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/transitions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"transitionType\":\"CROSSFADE\",\"transitionDurationSeconds\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TRANSITION_SETTINGS_INVALID"));
  }

  @Test
  void rejectsDurationAboveMaximumAndDurationLongerThanAShortClip() throws Exception {
    VideoProject project = createProject("Unsafe duration", "Reject unsafe durations.");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/transitions")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"transitionType\":\"DISSOLVE\",\"transitionDurationSeconds\":1.6}"))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TRANSITION_SETTINGS_INVALID"));

    VideoAsset asset = new VideoAsset(); asset.setOriginalFilename("short.mp4"); asset.setStoredFilename("short.mp4");
    asset.setStoredPath("short.mp4"); asset.setFileType("video/mp4"); asset.setFileSize(1); asset.setDurationSeconds(0.3);
    asset = assetRepository.save(asset);
    VideoProjectBackground background = new VideoProjectBackground(); background.setProject(project); background.setVideoAsset(asset);
    background.setSequenceOrder(1); background.setStartOffsetSeconds(0d); background.setDurationSeconds(0.3);
    backgroundRepository.save(background);
    mockMvc.perform(put("/api/projects/" + project.getId() + "/transitions")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"transitionType\":\"WIPE_LEFT\",\"transitionDurationSeconds\":0.4}"))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TRANSITION_SETTINGS_INVALID"));
  }

  private VideoProject createProject(String name, String story) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText(story);
    return projectRepository.save(project);
  }
}
