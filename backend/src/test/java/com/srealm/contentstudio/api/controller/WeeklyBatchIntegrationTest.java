package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.service.WeeklyBatchProcessor;
import com.srealm.contentstudio.service.WeeklyBatchService;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WeeklyBatchIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired VideoProjectRepository projects;
  @Autowired WeeklyBatchItemRepository items;
  @Autowired WeeklyBatchRepository batches;
  @Autowired GeneratedVideoRepository generatedVideos;
  @MockBean WeeklyBatchProcessor processor;
  @Autowired WeeklyBatchService batchService;

  @Test
  void createsSmallerBatchWithDefaultsOverridesSlotsAndNoRendering() throws Exception {
    String response = mockMvc.perform(post("/api/weekly-batches")
            .contentType(MediaType.APPLICATION_JSON).content(request(7)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("READY"))
        .andExpect(jsonPath("$.totalProjects").value(7))
        .andExpect(jsonPath("$.completedProjects").value(0))
        .andExpect(jsonPath("$.subtitleDisplayMode").value("WORD_BY_WORD"))
        .andExpect(jsonPath("$.items[0].productionDay").value(1))
        .andExpect(jsonPath("$.items[0].dailySlot").value(1))
        .andExpect(jsonPath("$.items[3].productionDay").value(2))
        .andExpect(jsonPath("$.items[6].productionDay").value(3))
        .andExpect(jsonPath("$.items[1].selectedVoice").value("piper:en_US-amy-medium"))
        .andReturn().getResponse().getContentAsString();
    JsonNode json = objectMapper.readTree(response);
    assertThat(projects.count()).isEqualTo(7);
    assertThat(generatedVideos.count()).isZero();
    assertThat(json.path("startedAt").isNull()).isTrue();
  }

  @Test
  void createsFullBatchAndRejectsMoreThanTwentyOne() throws Exception {
    mockMvc.perform(post("/api/weekly-batches").contentType(MediaType.APPLICATION_JSON).content(request(21)))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.items.length()").value(21))
        .andExpect(jsonPath("$.items[20].productionDay").value(7))
        .andExpect(jsonPath("$.items[20].dailySlot").value(3));
    mockMvc.perform(post("/api/weekly-batches").contentType(MediaType.APPLICATION_JSON).content(request(22)))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void reordersStoriesAndReassignsWeeklySlots() throws Exception {
    JsonNode created = create(4);
    long id = created.path("id").asLong();
    String ids = "[" + created.path("items").get(3).path("id").asLong() + ","
        + created.path("items").get(0).path("id").asLong() + ","
        + created.path("items").get(1).path("id").asLong() + ","
        + created.path("items").get(2).path("id").asLong() + "]";
    mockMvc.perform(put("/api/weekly-batches/" + id + "/reorder")
            .contentType(MediaType.APPLICATION_JSON).content("{\"itemIds\":" + ids + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].storyText").value("Story 4"))
        .andExpect(jsonPath("$.items[0].productionDay").value(1))
        .andExpect(jsonPath("$.items[3].productionDay").value(2));
  }

  @Test
  void explicitStartRetryAndCancelPersistQueueState() throws Exception {
    JsonNode created = create(3);
    long batchId = created.path("id").asLong();
    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/start"))
        .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PROCESSING"));

    var batch = batches.findById(batchId).orElseThrow();
    batch.setStatus(WeeklyBatchStatus.PARTIAL);
    batches.save(batch);

    var first = items.findAllByBatchIdOrderBySequenceOrderAsc(batchId).get(0);
    first.setStatus(WeeklyBatchItemStatus.FAILED); first.setFailureReason("FFmpeg render failed"); items.save(first);
    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/items/" + first.getId() + "/retry"))
        .andExpect(status().isAccepted());
    assertThat(items.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(WeeklyBatchItemStatus.QUEUED);

    first.setStatus(WeeklyBatchItemStatus.FAILED); items.save(first);
    batch = batches.findById(batchId).orElseThrow();
    batch.setStatus(WeeklyBatchStatus.PARTIAL);
    batches.save(batch);
    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/retry-failed"))
        .andExpect(status().isAccepted());
    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/cancel"))
        .andExpect(status().isOk());
    assertThat(items.findAllByBatchIdOrderBySequenceOrderAsc(batchId))
        .allMatch(item -> item.getStatus() == WeeklyBatchItemStatus.CANCELLED);
  }

  @Test
  void listAndDetailRemainAvailableForPolling() throws Exception {
    long id = create(2).path("id").asLong();
    mockMvc.perform(get("/api/weekly-batches")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
    mockMvc.perform(get("/api/weekly-batches/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.queuedProjects").value(2));
  }

  @Test
  void calculatesPartialAndCompletedStatesAndExposesGeneratedVideoAssociation() throws Exception {
    long id = create(2).path("id").asLong();
    var batchItems = items.findAllByBatchIdOrderBySequenceOrderAsc(id);
    batchItems.get(0).setStatus(WeeklyBatchItemStatus.COMPLETED);
    batchItems.get(0).setGeneratedVideoId(44L);
    batchItems.get(1).setStatus(WeeklyBatchItemStatus.FAILED);
    items.saveAll(batchItems);
    batchService.recalculate(id);
    mockMvc.perform(get("/api/weekly-batches/" + id))
        .andExpect(jsonPath("$.status").value("PARTIAL"))
        .andExpect(jsonPath("$.items[0].generatedVideoId").value(44));

    batchItems.get(1).setStatus(WeeklyBatchItemStatus.COMPLETED);
    items.save(batchItems.get(1));
    batchService.recalculate(id);
    mockMvc.perform(get("/api/weekly-batches/" + id))
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.completedProjects").value(2));
  }

  private JsonNode create(int count) throws Exception {
    String body = mockMvc.perform(post("/api/weekly-batches").contentType(MediaType.APPLICATION_JSON).content(request(count)))
        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(body);
  }

  private String request(int count) {
    String stories = IntStream.rangeClosed(1, count)
        .mapToObj(index -> "{\"text\":\"Story " + index + "\"" + (index == 2 ? ",\"voiceOverride\":\"piper:en_US-amy-medium\"" : "") + "}")
        .collect(java.util.stream.Collectors.joining(","));
    return "{\"name\":\"Week Test\",\"weekStartDate\":\"2026-08-10\","
        + "\"defaultVoice\":\"piper:en_US-ryan-medium\",\"stories\":[" + stories + "],"
        + "\"subtitleDisplayMode\":\"WORD_BY_WORD\",\"subtitleFontFamily\":\"Arial\","
        + "\"transitionType\":\"WIPE_LEFT\",\"transitionDurationSeconds\":0.4,"
        + "\"narrationVolumePercent\":100,\"originalAudioVolumePercent\":15,\"muteOriginalAudio\":false}";
  }
}
