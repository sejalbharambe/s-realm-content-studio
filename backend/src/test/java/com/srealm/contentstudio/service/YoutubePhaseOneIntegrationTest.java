package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.*;
import com.srealm.contentstudio.api.dto.*;
import com.srealm.contentstudio.domain.*;
import com.srealm.contentstudio.repository.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest @Transactional
class YoutubePhaseOneIntegrationTest {
 @Autowired YoutubePublishingSettingsService settings;
 @Autowired YoutubeScheduleService schedules;
 @Autowired WeeklyBatchRepository batches;
 @Autowired WeeklyBatchItemRepository items;
 @Autowired VideoProjectRepository projects;
 @Autowired GeneratedVideoRepository generatedVideos;

 @Test void persistsSettingsAndValidatesTimezone(){var saved=settings.update(new YoutubePublishingSettingsRequest("Asia/Kolkata",LocalTime.of(8,45),LocalTime.of(9,30),LocalTime.of(13,40),LocalTime.of(14,30),LocalTime.of(19,40),LocalTime.of(20,30),"24","en",false,"S-Realm Visuals",""));assertThat(settings.get()).isEqualTo(saved);assertThatThrownBy(()->settings.update(new YoutubePublishingSettingsRequest("Wrong/Zone",LocalTime.NOON,LocalTime.of(13,0),LocalTime.of(14,0),LocalTime.of(15,0),LocalTime.of(18,0),LocalTime.of(19,0),"24","en",false,"S-Realm Visuals",""))).hasMessageContaining("Invalid timezone");}

 @Test void generatesThreeDailyWindowsPersistsEditsAndRegeneratesWithoutUploading(){WeeklyBatch batch=completedBatch(4);List<YoutubeScheduleResponse> first=schedules.prepare(batch.getId());assertThat(first).hasSize(4);assertThat(schedules.prepare(batch.getId())).extracting(YoutubeScheduleResponse::scheduledAt).containsExactlyElementsOf(first.stream().map(YoutubeScheduleResponse::scheduledAt).toList());ZoneId zone=ZoneId.of("Asia/Kolkata");for(var entry:first){LocalTime time=entry.scheduledAt().atZone(zone).toLocalTime();assertThat(time.getMinute()%15).isNotZero();if(entry.dailySlot()==1)assertThat(time).isBetween(LocalTime.of(8,45),LocalTime.of(9,30));if(entry.dailySlot()==2)assertThat(time).isBetween(LocalTime.of(13,40),LocalTime.of(14,30));if(entry.dailySlot()==3)assertThat(time).isBetween(LocalTime.of(19,40),LocalTime.of(20,30));assertThat(entry.youtubeVideoId()).isNull();}
  for(int i=1;i<first.size();i++)assertThat(Duration.between(first.get(i-1).scheduledAt(),first.get(i).scheduledAt())).isGreaterThanOrEqualTo(Duration.ofHours(3));
  LocalDateTime edited=first.get(3).scheduledLocalDateTime().withHour(9).withMinute(7);var changed=schedules.edit(batch.getId(),first.get(3).id(),new YoutubeScheduleEditRequest(edited));assertThat(changed.scheduledLocalDateTime()).isEqualTo(edited);assertThat(schedules.regenerate(batch.getId())).hasSize(4);
 }

 private WeeklyBatch completedBatch(int count){WeeklyBatch batch=new WeeklyBatch();batch.setName("Completed week");batch.setWeekStartDate(LocalDate.of(2026,8,10));batch.setStatus(WeeklyBatchStatus.COMPLETED);batch.setTotalProjects(count);batch.setCompletedProjects(count);batch.setDefaultVoice("piper:en_US-amy-medium");batch=batches.save(batch);for(int index=0;index<count;index++){VideoProject project=new VideoProject();project.setProjectName("Video "+(index+1));project.setStoryText("Story "+(index+1));project.setStatus(ProjectStatus.COMPLETED);project=projects.save(project);GeneratedVideo video=new GeneratedVideo();video.setProjectId(project.getId());video.setFilePath("test-video-"+index+".mp4");video.setFileName("test-video-"+index+".mp4");video.setStatus(GeneratedVideoStatus.COMPLETED);video=generatedVideos.save(video);WeeklyBatchItem item=new WeeklyBatchItem();item.setBatch(batch);item.setProject(project);item.setSequenceOrder(index+1);item.setProductionDay(index/3+1);item.setDailySlot(index%3+1);item.setSelectedVoice("piper:en_US-amy-medium");item.setStatus(WeeklyBatchItemStatus.COMPLETED);item.setGeneratedVideoId(video.getId());items.save(item);}return batch;}
}
