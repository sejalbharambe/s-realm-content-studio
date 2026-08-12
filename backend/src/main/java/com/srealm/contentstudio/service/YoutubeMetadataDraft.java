package com.srealm.contentstudio.service;

import java.util.List;

public record YoutubeMetadataDraft(
    String title,
    String description,
    List<String> hashtags,
    List<String> tags,
    String categoryId,
    String language,
    boolean madeForKids) {}
