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
class SubtitleStyleIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired VideoProjectRepository projects;

  @Test
  void exposesDefaultsAndControlledFontCatalog() throws Exception {
    VideoProject project = project();
    mockMvc.perform(get("/api/projects/" + project.getId() + "/subtitle-style"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.fontFamily").value("Arial"))
        .andExpect(jsonPath("$.fontSize").value(48)).andExpect(jsonPath("$.position").value("BOTTOM"))
        .andExpect(jsonPath("$.displayMode").value("SENTENCE"));
    mockMvc.perform(get("/api/subtitle-styles/fonts")).andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Arial"))
        .andExpect(jsonPath("$[?(@.name == 'Segoe UI')]").exists());
  }

  @Test
  void persistsEverySubtitleStyleControl() throws Exception {
    VideoProject project = project();
    String body = """
        {"fontFamily":"Georgia","fontSize":72,"textColor":"#12ABEF","outlineColor":"#102030",
        "outlineWidth":4.5,"position":"TOP","bold":true,"backgroundEnabled":true,
        "backgroundColor":"#334455","backgroundOpacity":80,"displayMode":"WORD_BY_WORD"}
        """;
    mockMvc.perform(put("/api/projects/" + project.getId() + "/subtitle-style")
            .contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk()).andExpect(jsonPath("$.fontFamily").value("Georgia"))
        .andExpect(jsonPath("$.fontSize").value(72)).andExpect(jsonPath("$.textColor").value("#12ABEF"))
        .andExpect(jsonPath("$.outlineWidth").value(4.5)).andExpect(jsonPath("$.position").value("TOP"))
        .andExpect(jsonPath("$.bold").value(true)).andExpect(jsonPath("$.backgroundEnabled").value(true))
        .andExpect(jsonPath("$.backgroundOpacity").value(80))
        .andExpect(jsonPath("$.displayMode").value("WORD_BY_WORD"));
    mockMvc.perform(get("/api/projects/" + project.getId()))
        .andExpect(jsonPath("$.subtitleStyle.fontFamily").value("Georgia"))
        .andExpect(jsonPath("$.subtitleStyle.position").value("TOP"))
        .andExpect(jsonPath("$.subtitleStyle.displayMode").value("WORD_BY_WORD"));
  }

  @Test
  void rejectsArbitraryFontsMalformedColorsAndUnsafeSizes() throws Exception {
    VideoProject project = project();
    String invalidFont = """
        {"fontFamily":"../../fonts/evil.ttf","fontSize":48,"textColor":"#FFFFFF","outlineColor":"#000000",
        "outlineWidth":2,"position":"BOTTOM","bold":false,"backgroundEnabled":false,
        "backgroundColor":"#000000","backgroundOpacity":65}
        """;
    mockMvc.perform(put("/api/projects/" + project.getId() + "/subtitle-style")
            .contentType(MediaType.APPLICATION_JSON).content(invalidFont))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SUBTITLE_STYLE_INVALID"));
    String invalidValues = invalidFont.replace("../../fonts/evil.ttf", "Arial")
        .replace("\"fontSize\":48", "\"fontSize\":120")
        .replace("#FFFFFF", "white");
    mockMvc.perform(put("/api/projects/" + project.getId() + "/subtitle-style")
            .contentType(MediaType.APPLICATION_JSON).content(invalidValues))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  private VideoProject project() {
    VideoProject value = new VideoProject(); value.setProjectName("Styled captions"); value.setStoryText("Style me.");
    return projects.save(value);
  }
}
