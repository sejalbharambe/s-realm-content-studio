package com.srealm.contentstudio.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.domain.MusicAsset;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.repository.MusicAssetRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import java.time.Instant;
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
class ProjectMusicIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private VideoProjectRepository projectRepository;
  @Autowired private MusicAssetRepository musicRepository;

  @Test
  void defaultsToNoMusicAndPersistsSelectionAndVolume() throws Exception {
    VideoProject project = project("Music settings");
    MusicAsset music = music("calm.mp3");

    mockMvc.perform(get("/api/projects/" + project.getId() + "/music"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.musicAsset").doesNotExist())
        .andExpect(jsonPath("$.volumePercent").value(15));

    mockMvc.perform(put("/api/projects/" + project.getId() + "/music")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"musicAssetId\":" + music.getId() + ",\"volumePercent\":22}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.musicAsset.id").value(music.getId()))
        .andExpect(jsonPath("$.volumePercent").value(22));

    mockMvc.perform(get("/api/projects/" + project.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.music.musicAsset.originalFilename").value("calm.mp3"))
        .andExpect(jsonPath("$.music.volumePercent").value(22));

    mockMvc.perform(put("/api/projects/" + project.getId() + "/music")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"musicAssetId\":null,\"volumePercent\":15}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.musicAsset").doesNotExist());
  }

  @Test
  void rejectsMissingTrackAndOutOfRangeVolume() throws Exception {
    VideoProject project = project("Invalid music settings");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/music")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"musicAssetId\":999999,\"volumePercent\":15}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("MUSIC_NOT_FOUND"));
    mockMvc.perform(put("/api/projects/" + project.getId() + "/music")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"musicAssetId\":null,\"volumePercent\":51}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  private VideoProject project(String name) {
    VideoProject project = new VideoProject();
    project.setProjectName(name);
    project.setStoryText("A sufficiently descriptive project story for testing background music settings.");
    return projectRepository.save(project);
  }

  private MusicAsset music(String name) {
    MusicAsset asset = new MusicAsset();
    asset.setOriginalFilename(name);
    asset.setStoredFilename("stored-" + name);
    asset.setStoredPath("C:/missing/" + name);
    asset.setFileType("audio/mpeg");
    asset.setFormat("mp3");
    asset.setFileSize(100L);
    asset.setDurationSeconds(10d);
    asset.setCreatedAt(Instant.now());
    return musicRepository.save(asset);
  }
}
