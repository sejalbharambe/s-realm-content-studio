package com.srealm.contentstudio.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.api.dto.VideoAssetResponse;
import com.srealm.contentstudio.service.VideoAssetService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AssetControllerTest {

  @Mock private VideoAssetService videoAssetService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(new AssetController(videoAssetService))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();
  }

  @Test
  void listsAssets() throws Exception {
    given(videoAssetService.listAssets())
        .willReturn(
            List.of(
                new VideoAssetResponse(
                    1L,
                    "sample.mp4",
                    "uuid.mp4",
                    "video/mp4",
                    1200L,
                    12.5,
                    1920,
                    1080,
                    Instant.parse("2026-08-07T10:00:00Z"),
                    "/api/assets/1/file")));

    mockMvc
        .perform(get("/api/assets"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1L))
        .andExpect(jsonPath("$[0].originalFilename").value("sample.mp4"));
  }

  @Test
  void uploadsAsset() throws Exception {
    given(videoAssetService.uploadAsset(any()))
        .willReturn(
            new VideoAssetResponse(
                2L,
                "clip.mp4",
                "uuid.mp4",
                "video/mp4",
                2048L,
                8.0,
                1280,
                720,
                Instant.parse("2026-08-07T10:10:00Z"),
                "/api/assets/2/file"));

    MockMultipartFile file =
        new MockMultipartFile("file", "clip.mp4", MediaType.valueOf("video/mp4").toString(), new byte[] {1, 2, 3});

    mockMvc
        .perform(multipart("/api/assets").file(file))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.asset.id").value(2L));
  }

  @Test
  void getsAsset() throws Exception {
    given(videoAssetService.getAsset(7L))
        .willReturn(
            new VideoAssetResponse(
                7L,
                "clip.mp4",
                "uuid.mp4",
                "video/mp4",
                2048L,
                8.0,
                1280,
                720,
                Instant.parse("2026-08-07T10:10:00Z"),
                "/api/assets/7/file"));

    mockMvc
        .perform(get("/api/assets/7"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(7L));
  }

  @Test
  void deletesAsset() throws Exception {
    mockMvc.perform(delete("/api/assets/9")).andExpect(status().isNoContent());
    verify(videoAssetService).deleteAsset(9L);
  }
}
