package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class VideoProjectIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private VideoProjectRepository projectRepository;

  @Test
  void createsProject() throws Exception {
    String longStory =
        "This is a long story meant to satisfy validation and exercise PostgreSQL persistence for a real project creation request. "
            + "It describes a reflective creator, a quiet room, and a sequence of scenes that will later become a video narrative "
            + "with a clear emotional arc, visual pacing, and enough detail to exceed the old VARCHAR(255) limit safely.";

    mockMvc
        .perform(
            post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "projectName": "Launch Trailer",
                      "storyText": "%s"
                    }
                    """
                        .formatted(longStory)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.projectName").value("Launch Trailer"))
        .andExpect(jsonPath("$.status").value("VOICE_PENDING"))
        .andExpect(jsonPath("$.storyText").value(longStory));
  }

  @Test
  void rejectsInvalidProject() throws Exception {
    mockMvc
        .perform(
            post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "projectName": "",
                      "storyText": "short"
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.message").exists());
  }

  @Test
  void listsGetsAndDeletesProjects() throws Exception {
    VideoProject project = new VideoProject();
    project.setProjectName("Existing Project");
    project.setStoryText(
        "This is a valid project story with enough length to pass validation and to verify the CRUD flow from the API layer into PostgreSQL.");
    project = projectRepository.save(project);

    mockMvc
        .perform(get("/api/projects"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(project.getId()));

    mockMvc
        .perform(get("/api/projects/" + project.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.projectName").value("Existing Project"));

    mockMvc.perform(delete("/api/projects/" + project.getId())).andExpect(status().isNoContent());
    assertThat(projectRepository.existsById(project.getId())).isFalse();
  }

  @Test
  void generatesRealNarrationWithTheLocalTtsProvider() throws Exception {
    VideoProject project = new VideoProject();
    project.setProjectName("Voice Test");
    project.setStoryText(
        "This story is long enough for project validation and is intended to drive the voice step in development mode.");
    project = projectRepository.save(project);

    mockMvc
        .perform(get("/api/tts/voices"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].provider").value("LOCAL"));

    mockMvc
        .perform(
            post("/api/projects/" + project.getId() + "/voice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "selectedVoice": "kevin16"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.state").value("READY"))
        .andExpect(jsonPath("$.message").value("Voice generated successfully"))
        .andExpect(jsonPath("$.selectedVoice").value("kevin16"))
        .andExpect(jsonPath("$.narrationAudio").exists())
        .andExpect(jsonPath("$.narrationAudio.durationSeconds").isNumber());
  }
}
