package com.srealm.contentstudio.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity @Table(name="youtube_publishing_settings")
public class YoutubePublishingSettings {
  @Id private Long id=1L;
  @Column(nullable=false) private String timezone="Asia/Kolkata";
  @Column(name="morning_start", nullable=false) private LocalTime morningStart=LocalTime.of(8,45);
  @Column(name="morning_end", nullable=false) private LocalTime morningEnd=LocalTime.of(9,30);
  @Column(name="afternoon_start", nullable=false) private LocalTime afternoonStart=LocalTime.of(13,40);
  @Column(name="afternoon_end", nullable=false) private LocalTime afternoonEnd=LocalTime.of(14,30);
  @Column(name="evening_start", nullable=false) private LocalTime eveningStart=LocalTime.of(19,40);
  @Column(name="evening_end", nullable=false) private LocalTime eveningEnd=LocalTime.of(20,30);
  @Column(name="default_category_id", nullable=false) private String defaultCategoryId="24";
  @Column(name="default_language", nullable=false) private String defaultLanguage="en";
  @Column(name="default_made_for_kids", nullable=false) private boolean defaultMadeForKids;
  @Column(name="brand_name") private String brandName="S-Realm Visuals";
  @Column(name="description_footer", columnDefinition="TEXT") private String descriptionFooter;
  @Column(name="updated_at", nullable=false) private Instant updatedAt;
  @PrePersist @PreUpdate void touch(){updatedAt=Instant.now();}
  public Long getId(){return id;} public void setId(Long v){id=v;}
  public String getTimezone(){return timezone;} public void setTimezone(String v){timezone=v;}
  public LocalTime getMorningStart(){return morningStart;} public void setMorningStart(LocalTime v){morningStart=v;}
  public LocalTime getMorningEnd(){return morningEnd;} public void setMorningEnd(LocalTime v){morningEnd=v;}
  public LocalTime getAfternoonStart(){return afternoonStart;} public void setAfternoonStart(LocalTime v){afternoonStart=v;}
  public LocalTime getAfternoonEnd(){return afternoonEnd;} public void setAfternoonEnd(LocalTime v){afternoonEnd=v;}
  public LocalTime getEveningStart(){return eveningStart;} public void setEveningStart(LocalTime v){eveningStart=v;}
  public LocalTime getEveningEnd(){return eveningEnd;} public void setEveningEnd(LocalTime v){eveningEnd=v;}
  public String getDefaultCategoryId(){return defaultCategoryId;} public void setDefaultCategoryId(String v){defaultCategoryId=v;}
  public String getDefaultLanguage(){return defaultLanguage;} public void setDefaultLanguage(String v){defaultLanguage=v;}
  public boolean isDefaultMadeForKids(){return defaultMadeForKids;} public void setDefaultMadeForKids(boolean v){defaultMadeForKids=v;}
  public String getBrandName(){return brandName;} public void setBrandName(String v){brandName=v;}
  public String getDescriptionFooter(){return descriptionFooter;} public void setDescriptionFooter(String v){descriptionFooter=v;}
  public Instant getUpdatedAt(){return updatedAt;}
}
