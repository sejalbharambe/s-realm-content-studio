package com.srealm.contentstudio.api.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.srealm.contentstudio.service.YoutubeConnectionService;
import com.srealm.contentstudio.service.YoutubePublishingSettingsService;
import com.srealm.contentstudio.service.exception.YoutubeChannelLookupException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class YoutubeControllerTest {

  private MockMvc mockMvc;
  private YoutubeConnectionService connection;

  @BeforeEach
  void setUp() {
    connection = mock(YoutubeConnectionService.class);
    YoutubePublishingSettingsService settings = mock(YoutubePublishingSettingsService.class);
    mockMvc = MockMvcBuilders.standaloneSetup(new YoutubeController(connection, settings)).build();
  }

  @Test
  void callbackRedirectsWithSafeFailureStageWhenOauthFlowFails() throws Exception {
    when(connection.frontendSettingsUri()).thenReturn("http://localhost:9000/settings");
    when(connection.callback("code", "state"))
        .thenThrow(
            new YoutubeChannelLookupException(
                "INSUFFICIENT_SCOPE",
                "YouTube authorization is missing the channel lookup permissions.",
                403,
                "insufficientPermissions"));

    mockMvc
        .perform(get("/api/youtube/oauth/callback").param("code", "code").param("state", "state"))
        .andExpect(status().isFound())
        .andExpect(
            header()
                .string(
                    "Location",
                    org.hamcrest.Matchers.containsString("youtube=error")))
        .andExpect(
            header()
                .string(
                    "Location",
                    org.hamcrest.Matchers.containsString("youtubeStage=channel_lookup")))
        .andExpect(
            header()
                .string(
                    "Location",
                    org.hamcrest.Matchers.containsString("youtubeIssue=INSUFFICIENT_SCOPE")));
  }
}
