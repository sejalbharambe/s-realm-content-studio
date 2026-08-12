package com.srealm.contentstudio.api.dto;

public record YoutubePublishingMetadataRequest(
    String title,
    String description,
    java.util.List<String> hashtags,
    java.util.List<String> tags,
    String categoryId,
    String language,
    Boolean madeForKids) {}
