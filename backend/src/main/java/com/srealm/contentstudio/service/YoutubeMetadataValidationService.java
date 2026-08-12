package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.YoutubeMetadataQualityResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class YoutubeMetadataValidationService {

  private static final Pattern LANGUAGE = Pattern.compile("^[a-z]{2}([_-][A-Za-z]{2})?$");

  public List<String> validate(YoutubeMetadataDraft draft) {
    List<String> errors = new ArrayList<>();
    if (draft.title() == null || draft.title().trim().isEmpty()) {
      errors.add("Title is required");
    } else if (draft.title().trim().length() > 100) {
      errors.add("Title must be 100 characters or fewer");
    }

    if (draft.description() == null || draft.description().trim().isEmpty()) {
      errors.add("Description is required");
    } else if (draft.description().trim().length() > 5000) {
      errors.add("Description must be 5000 characters or fewer");
    }

    if (draft.hashtags() == null || draft.hashtags().isEmpty()) {
      errors.add("At least one hashtag is required");
    } else if (draft.hashtags().size() > 7) {
      errors.add("Hashtags must contain 7 or fewer entries");
    }

    if (draft.tags() == null || draft.tags().isEmpty()) {
      errors.add("At least one tag is required");
    } else {
      int totalLength = draft.tags().stream().mapToInt(value -> value == null ? 0 : value.trim().length()).sum();
      if (totalLength > 500) {
        errors.add("Tags must total 500 characters or fewer");
      }
    }

    if (draft.categoryId() == null || draft.categoryId().trim().isEmpty()) {
      errors.add("Category is required");
    }

    if (draft.language() == null || draft.language().trim().isEmpty()) {
      errors.add("Language is required");
    } else if (!LANGUAGE.matcher(draft.language().trim()).matches()) {
      errors.add("Language must use a valid YouTube language code");
    }

    return errors;
  }

  public YoutubeMetadataQualityResponse quality(
      YoutubeMetadataDraft draft,
      boolean duplicateTitleWarning,
      boolean duplicateDescriptionWarning) {
    int titleLength = draft.title() == null ? 0 : draft.title().trim().length();
    boolean titleLengthWithinTargetRange = titleLength >= 40 && titleLength <= 70;
    boolean descriptionPresent = draft.description() != null && !draft.description().trim().isEmpty();
    boolean hashtagsPresent = draft.hashtags() != null && !draft.hashtags().isEmpty();
    boolean tagsPresent = draft.tags() != null && !draft.tags().isEmpty();
    return new YoutubeMetadataQualityResponse(
        titleLength,
        titleLengthWithinTargetRange,
        descriptionPresent,
        hashtagsPresent,
        tagsPresent,
        duplicateTitleWarning,
        duplicateDescriptionWarning);
  }

  public static String normalize(String value) {
    return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
  }
}
