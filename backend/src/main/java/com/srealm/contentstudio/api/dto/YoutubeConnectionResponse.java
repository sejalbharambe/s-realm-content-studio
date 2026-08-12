package com.srealm.contentstudio.api.dto;
import java.time.Instant;
public record YoutubeConnectionResponse(boolean connected, boolean configured, String channelName, String channelId, Instant connectedAt, boolean uploadScopeGranted, boolean reconnectRequired, boolean publishingEnabled) {}
