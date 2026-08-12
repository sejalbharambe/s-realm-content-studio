package com.srealm.contentstudio.service;
import com.srealm.contentstudio.api.dto.*;
import com.srealm.contentstudio.domain.YoutubePublishingSettings;
import com.srealm.contentstudio.repository.YoutubePublishingSettingsRepository;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class YoutubePublishingSettingsService {
 private final YoutubePublishingSettingsRepository repository; private final YoutubeProperties properties;
 public YoutubePublishingSettingsService(YoutubePublishingSettingsRepository r,YoutubeProperties p){repository=r;properties=p;}
 @Transactional public YoutubePublishingSettings entity(){return repository.findById(1L).orElseGet(()->{var s=new YoutubePublishingSettings();if(properties.defaultTimezone()!=null&&!properties.defaultTimezone().isBlank())s.setTimezone(properties.defaultTimezone());return repository.save(s);});}
 @Transactional public YoutubePublishingSettingsResponse get(){return YoutubePublishingSettingsResponse.from(entity());}
 @Transactional public YoutubePublishingSettingsResponse update(YoutubePublishingSettingsRequest r){try{ZoneId.of(r.timezone());}catch(Exception e){throw new YoutubePublishingException("Invalid timezone: "+r.timezone());}validate("Morning",r.morningStart(),r.morningEnd());validate("Afternoon",r.afternoonStart(),r.afternoonEnd());validate("Evening",r.eveningStart(),r.eveningEnd());if(r.defaultCategoryId()==null||r.defaultCategoryId().isBlank())throw new YoutubePublishingException("Default category is required");if(r.defaultLanguage()==null||r.defaultLanguage().isBlank())throw new YoutubePublishingException("Default language is required");var s=entity();s.setTimezone(r.timezone());s.setMorningStart(r.morningStart());s.setMorningEnd(r.morningEnd());s.setAfternoonStart(r.afternoonStart());s.setAfternoonEnd(r.afternoonEnd());s.setEveningStart(r.eveningStart());s.setEveningEnd(r.eveningEnd());s.setDefaultCategoryId(r.defaultCategoryId().trim());s.setDefaultLanguage(r.defaultLanguage().trim());s.setDefaultMadeForKids(r.defaultMadeForKids());s.setBrandName(blankToNull(r.brandName()));s.setDescriptionFooter(blankToNull(r.descriptionFooter()));return YoutubePublishingSettingsResponse.from(repository.save(s));}
 private static void validate(String name,java.time.LocalTime start,java.time.LocalTime end){if(!end.isAfter(start))throw new YoutubePublishingException(name+" publishing window must end after it starts");}
 private static String blankToNull(String value){return value==null||value.isBlank()?null:value.trim();}
}
