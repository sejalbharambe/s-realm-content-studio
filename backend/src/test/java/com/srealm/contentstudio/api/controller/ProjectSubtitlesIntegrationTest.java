package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.NarrationAudio;
import com.srealm.contentstudio.domain.SubtitleSegment;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.NarrationAudioRepository;
import com.srealm.contentstudio.repository.SubtitleSegmentRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import java.util.List;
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
class ProjectSubtitlesIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private NarrationAudioRepository narrationAudioRepository;
  @Autowired private SubtitleSegmentRepository subtitleSegmentRepository;

  @Test
  void returnsNotFoundWhenTheProjectDoesNotExist() throws Exception {
    mockMvc
        .perform(post("/api/projects/999999/subtitles/generate"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
  }

  @Test
  void returnsNotFoundWhenNarrationIsMissing() throws Exception {
    VideoProject project = createProject("Missing narration", "A story that has no audio.");

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/subtitles/generate"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NARRATION_NOT_FOUND"));
  }

  @Test
  void generatesAndPersistsTimedSubtitles() throws Exception {
    VideoProject project =
        createProject(
            "Subtitle project",
            "Once upon a time, the lantern glowed. The fox listened carefully. A quiet road led home. Morning came softly. The village woke slowly.");
    createNarration(project, 18d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/subtitles/generate"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.projectId").value(project.getId()))
        .andExpect(jsonPath("$.subtitles.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
        .andExpect(jsonPath("$.subtitles[0].sequenceOrder").value(1))
        .andExpect(jsonPath("$.subtitles[0].text").exists());

    mockMvc
        .perform(get("/api/projects/" + project.getId() + "/subtitles"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.subtitles.length()").value(3));

    assertThat(subtitleSegmentRepository.countByProjectId(project.getId())).isEqualTo(3);
  }

  @Test
  void allowsEditingSubtitleTextAndKeepsTheSequence() throws Exception {
    VideoProject project =
        createProject(
            "Edit subtitles",
            "First line. Second line. Third line. Fourth line. Fifth line.");
    createNarration(project, 12d);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/subtitles/generate")).andExpect(status().isCreated());

    List<SubtitleSegment> segments = subtitleSegmentRepository.findAllByProjectIdOrderBySequenceOrderAsc(project.getId());
    assertThat(segments.size()).isGreaterThanOrEqualTo(3);
    SubtitleSegment first = segments.get(0);

    mockMvc
        .perform(
            put("/api/projects/" + project.getId() + "/subtitles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"subtitles":[{"id":%d,"text":"Updated opening line."},{"id":%d,"text":"Second line stays."},{"id":%d,"text":"Third line stays."}]}
                    """
                        .formatted(first.getId(), segments.get(1).getId(), segments.get(2).getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.subtitles[0].text").value("Updated opening line."));
  }

  @Test
  void deletesSubtitleSequences() throws Exception {
    VideoProject project = createProject("Delete subtitles", "One. Two. Three.");
    createNarration(project, 9d);

    mockMvc.perform(post("/api/projects/" + project.getId() + "/subtitles/generate")).andExpect(status().isCreated());
    assertThat(subtitleSegmentRepository.countByProjectId(project.getId())).isGreaterThan(0);

    mockMvc.perform(delete("/api/projects/" + project.getId() + "/subtitles")).andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/projects/" + project.getId() + "/subtitles"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.subtitles.length()").value(0));

    assertThat(subtitleSegmentRepository.countByProjectId(project.getId())).isZero();
  }

  @Test
  void handlesAnEmptyStoryWithoutCreatingSegments() throws Exception {
    VideoProject project = createProject("Empty story", "   ");
    createNarration(project, 6d);

    mockMvc
        .perform(post("/api/projects/" + project.getId() + "/subtitles/generate"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.subtitles.length()").value(0))
        .andExpect(jsonPath("$.totalDurationSeconds").value(0.0));
  }

  private VideoProject createProject(String name, String story) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText(story);
    return projectRepository.save(project);
  }

  private NarrationAudio createNarration(VideoProject project, double durationSeconds) {
    NarrationAudio narration = new NarrationAudio();
    narration.setProject(project);
    narration.setFilePath("/tmp/" + project.getProjectName().replace(' ', '_') + ".wav");
    narration.setDurationSeconds(durationSeconds);
    narration.setFormat("wav");
    narration.setSelectedVoice("female-soft");
    return narrationAudioRepository.save(narration);
  }
}
