package com.srealm.contentstudio.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.api.dto.YoutubeMetadataResponse;
import com.srealm.contentstudio.domain.GeneratedVideo;
import com.srealm.contentstudio.domain.GeneratedVideoStatus;
import com.srealm.contentstudio.domain.ProjectStatus;
import com.srealm.contentstudio.domain.VideoProject;
import com.srealm.contentstudio.domain.WeeklyBatch;
import com.srealm.contentstudio.domain.WeeklyBatchItem;
import com.srealm.contentstudio.domain.WeeklyBatchItemStatus;
import com.srealm.contentstudio.domain.WeeklyBatchStatus;
import com.srealm.contentstudio.repository.GeneratedVideoRepository;
import com.srealm.contentstudio.repository.VideoProjectRepository;
import com.srealm.contentstudio.repository.WeeklyBatchItemRepository;
import com.srealm.contentstudio.repository.WeeklyBatchRepository;
import com.srealm.contentstudio.repository.YoutubeMetadataRepository;
import com.srealm.contentstudio.service.YoutubeMetadataAiProvider;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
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
class YoutubeMetadataIntegrationTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired WeeklyBatchRepository batches;
  @Autowired WeeklyBatchItemRepository items;
  @Autowired VideoProjectRepository projects;
  @Autowired GeneratedVideoRepository generatedVideos;
  @Autowired YoutubeMetadataRepository metadataRepository;
  @MockBean YoutubeMetadataAiProvider aiProvider;

  @Test
  void generatesReviewsApprovesAndFlagsDuplicatesWithoutUploading() throws Exception {
    AtomicInteger callCount = new AtomicInteger();
    when(aiProvider.generate(any())).thenAnswer(invocation -> {
      var context = invocation.getArgument(0, com.srealm.contentstudio.service.YoutubeMetadataGenerationContext.class);
      int call = callCount.incrementAndGet();
      return new com.srealm.contentstudio.service.YoutubeMetadataDraft(
          "Story " + context.sequenceOrder() + " Title " + call,
          "A natural story description for item " + context.sequenceOrder() + " call " + call + ".",
          List.of("#ShortStory", "#StoryTime", "#SRealmVisuals"),
          List.of("short story", "storytime", "story " + context.sequenceOrder()),
          "24",
          "en",
          false);
    });

    long batchId = createCompletedBatch(2);

    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/publishing"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$[0].youtubeVideoId").doesNotExist());

    JsonNode generated = objectMapper.readTree(
        mockMvc.perform(post("/api/weekly-batches/" + batchId + "/publishing/metadata/generate"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].title").value("Story 1 Title 1"))
            .andExpect(jsonPath("$[1].title").value("Story 2 Title 2"))
            .andReturn()
            .getResponse()
            .getContentAsString());
    assertThat(generated).hasSize(2);

    mockMvc.perform(get("/api/weekly-batches/" + batchId + "/publishing"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].metadata.title").value("Story 1 Title 1"))
        .andExpect(jsonPath("$[0].metadata.status").value("GENERATED"));

    Long firstMetadataId = metadataRepository.findAll().get(0).getId();
    Long secondMetadataId = metadataRepository.findAll().get(1).getId();

    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/publishing/metadata/approve-all"))
        .andExpect(status().isOk());
    assertThat(metadataRepository.findAll()).allMatch(metadata -> metadata.getStatus() == com.srealm.contentstudio.domain.YoutubeMetadataStatus.APPROVED);

    mockMvc.perform(put("/api/weekly-batches/" + batchId + "/publishing/metadata/" + firstMetadataId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"title":"Story 1 Title 1 Updated","description":"A natural story description for item 1 call 1.","hashtags":["#ShortStory","#StoryTime"],"tags":["short story","storytime"],"categoryId":"24","language":"en","madeForKids":false}
                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));

    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/publishing/metadata/" + firstMetadataId + "/approve"))
        .andExpect(status().isOk());

    mockMvc.perform(post("/api/weekly-batches/" + batchId + "/publishing/metadata/" + secondMetadataId + "/regenerate"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("GENERATED"))
        .andExpect(jsonPath("$.title").value("Story 2 Title 3"));

    mockMvc.perform(put("/api/weekly-batches/" + batchId + "/publishing/metadata/" + secondMetadataId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"title":"Story 1 Title 1 Updated","description":"A natural story description for item 1 call 1.","hashtags":["#ShortStory","#StoryTime"],"tags":["short story","storytime"],"categoryId":"24","language":"en","madeForKids":false}
                """))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/weekly-batches/" + batchId + "/publishing/metadata"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].quality.duplicateTitleWarning").value(true))
        .andExpect(jsonPath("$[0].quality.duplicateDescriptionWarning").value(true))
        .andExpect(jsonPath("$[1].quality.duplicateTitleWarning").value(true))
        .andExpect(jsonPath("$[1].quality.duplicateDescriptionWarning").value(true));

    JsonNode schedules = objectMapper.readTree(
        mockMvc.perform(get("/api/weekly-batches/" + batchId + "/publishing"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
    assertThat(schedules.get(0).path("youtubeVideoId").isNull()).isTrue();
    assertThat(schedules.get(0).path("metadata").path("status").asText()).isEqualTo("APPROVED");
  }

  private long createCompletedBatch(int count) {
    WeeklyBatch batch = new WeeklyBatch();
    batch.setName("Phase Two Batch");
    batch.setWeekStartDate(LocalDate.of(2026, 8, 10));
    batch.setStatus(WeeklyBatchStatus.COMPLETED);
    batch.setTotalProjects(count);
    batch.setCompletedProjects(count);
    batch.setDefaultVoice("piper:en_US-amy-medium");
    batch = batches.save(batch);

    for (int index = 0; index < count; index++) {
      VideoProject project = new VideoProject();
      project.setProjectName("Video " + (index + 1));
      project.setStoryText("Story " + (index + 1));
      project.setStatus(ProjectStatus.COMPLETED);
      project = projects.save(project);

      GeneratedVideo generatedVideo = new GeneratedVideo();
      generatedVideo.setProjectId(project.getId());
      generatedVideo.setFilePath("video-" + (index + 1) + ".mp4");
      generatedVideo.setFileName("video-" + (index + 1) + ".mp4");
      generatedVideo.setStatus(GeneratedVideoStatus.COMPLETED);
      generatedVideo = generatedVideos.save(generatedVideo);

      WeeklyBatchItem item = new WeeklyBatchItem();
      item.setBatch(batch);
      item.setProject(project);
      item.setSequenceOrder(index + 1);
      item.setProductionDay(1);
      item.setDailySlot(index + 1);
      item.setSelectedVoice("piper:en_US-amy-medium");
      item.setStatus(WeeklyBatchItemStatus.COMPLETED);
      item.setGeneratedVideoId(generatedVideo.getId());
      items.save(item);
    }

    return batch.getId();
  }
}
