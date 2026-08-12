package com.srealm.contentstudio.service;

public record YoutubeMetadataGenerationContext(
    Long generatedVideoId,
    Long projectId,
    Long batchItemId,
    String batchName,
    String projectName,
    String storyText,
    String brandName,
    String descriptionFooter,
    String defaultCategoryId,
    String defaultLanguage,
    boolean defaultMadeForKids,
    int sequenceOrder) {}
