package com.srealm.contentstudio.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.VideoProject;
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
class ProjectAudioIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;

  @Test
  void returnsDefaultProjectAudioSettings() throws Exception {
    VideoProject project = project("Default audio");
    mockMvc.perform(get("/api/projects/" + project.getId() + "/audio"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.narrationVolumePercent").value(100))
        .andExpect(jsonPath("$.originalVideoAudioVolumePercent").value(15))
        .andExpect(jsonPath("$.muteOriginalVideoAudio").value(false));
  }

  @Test
  void persistsVolumeAdjustmentsAndMuteToggle() throws Exception {
    VideoProject project = project("Adjusted audio");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/audio")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "narrationVolumePercent": 125,
                  "originalVideoAudioVolumePercent": 35,
                  "muteOriginalVideoAudio": true
                }
                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.narrationVolumePercent").value(125))
        .andExpect(jsonPath("$.originalVideoAudioVolumePercent").value(35))
        .andExpect(jsonPath("$.muteOriginalVideoAudio").value(true));

    mockMvc.perform(get("/api/projects/" + project.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.audio.narrationVolumePercent").value(125))
        .andExpect(jsonPath("$.audio.originalVideoAudioVolumePercent").value(35))
        .andExpect(jsonPath("$.audio.muteOriginalVideoAudio").value(true));
  }

  @Test
  void rejectsAudioSettingsOutsideAllowedRanges() throws Exception {
    VideoProject project = project("Invalid audio");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/audio")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "narrationVolumePercent": 151,
                  "originalVideoAudioVolumePercent": 101,
                  "muteOriginalVideoAudio": false
                }
                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  private VideoProject project(String name) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText("A sufficiently descriptive story for project audio settings integration coverage.");
    return projectRepository.save(project);
  }
}
