package com.srealm.contentstudio.service;

public interface YoutubeMetadataAiProvider {
  YoutubeMetadataDraft generate(YoutubeMetadataGenerationContext context);
}
