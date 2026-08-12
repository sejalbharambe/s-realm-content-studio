package com.srealm.contentstudio.api.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.service.YoutubeScheduleService;
import com.srealm.contentstudio.service.YoutubeVideoUploadService;
import com.srealm.contentstudio.service.CorsProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(YoutubeScheduleController.class)
class YoutubeScheduleControllerTest {

  @Autowired private MockMvc mockMvc;
  @MockBean private YoutubeScheduleService schedules;
  @MockBean private YoutubeVideoUploadService uploads;
  @MockBean private CorsProperties corsProperties;

  @Test
  void exposesUploadEndpointsWithoutCallingRealServices() throws Exception {
    when(uploads.uploadWeek(1L)).thenReturn(List.of());
    when(uploads.refreshStatus(1L)).thenReturn(List.of());
    when(uploads.retryFailed(1L)).thenReturn(List.of());

    mockMvc.perform(post("/api/weekly-batches/1/publishing/upload-week"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/weekly-batches/1/publishing/refresh-status"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/weekly-batches/1/publishing/retry-failed-uploads"))
        .andExpect(status().isOk());

    verify(uploads).uploadWeek(1L);
    verify(uploads).refreshStatus(1L);
    verify(uploads).retryFailed(1L);
  }
}
