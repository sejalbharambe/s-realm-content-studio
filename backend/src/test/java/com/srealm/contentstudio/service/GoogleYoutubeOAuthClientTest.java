package com.srealm.contentstudio.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.YoutubeChannelLookupException;
import org.junit.jupiter.api.Test;

class GoogleYoutubeOAuthClientTest {

  @Test
  void parsesSuccessfulChannelLookupResponse() throws Exception {
    String json =
        """
        {"items":[{"id":"UC123","snippet":{"title":"S-Realm"}}]}
        """;

    var channel =
        GoogleYoutubeOAuthClient.channelFromBody(new ObjectMapper().readTree(json));

    assertThat(channel.id()).isEqualTo("UC123");
    assertThat(channel.name()).isEqualTo("S-Realm");
  }

  @Test
  void channelLookupUriKeepsCommaInPartParameter() {
    var uri = GoogleYoutubeOAuthClient.channelLookupUri();

    assertThat(uri.toString())
        .isEqualTo("https://www.googleapis.com/youtube/v3/channels?part=id,snippet&mine=true");
    assertThat(uri.getRawQuery()).isEqualTo("part=id,snippet&mine=true");
  }

  @Test
  void emptyItemsAreReportedAsNoChannelFound() throws Exception {
    String json = """
        {"items":[]}
        """;

    assertThatThrownBy(
            () -> GoogleYoutubeOAuthClient.channelFromBody(new ObjectMapper().readTree(json)))
        .isInstanceOf(YoutubeChannelLookupException.class)
        .hasMessageContaining("No YouTube channel was found");
  }

  @Test
  void insufficientPermissionsAreClassifiedSafely() {
    var failure =
        GoogleYoutubeOAuthClient.channelLookupFailure(
            403,
            """
            {"error":{"code":403,"message":"Request had insufficient authentication scopes.","errors":[{"reason":"insufficientPermissions","message":"Request had insufficient authentication scopes."}]}}
            """);

    assertThat(failure.issue()).isEqualTo("INSUFFICIENT_SCOPE");
    assertThat(failure.httpStatus()).isEqualTo(403);
    assertThat(failure.googleReason()).isEqualTo("insufficientPermissions");
    assertThat(failure.getMessage()).doesNotContain("access_token");
  }

  @Test
  void youtubeApiDisabledIsClassifiedSafely() {
    var failure =
        GoogleYoutubeOAuthClient.channelLookupFailure(
            403,
            """
            {"error":{"code":403,"message":"YouTube Data API has not been used in project 123 before or it is disabled.","errors":[{"reason":"accessNotConfigured","message":"YouTube Data API has not been used in project 123 before or it is disabled."}]}}
            """);

    assertThat(failure.issue()).isEqualTo("YOUTUBE_API_DISABLED");
    assertThat(failure.httpStatus()).isEqualTo(403);
    assertThat(failure.googleReason()).isEqualTo("accessNotConfigured");
  }

  @Test
  void unauthorizedLookupIsClassifiedAsHttpError() {
    var failure =
        GoogleYoutubeOAuthClient.channelLookupFailure(
            401,
            """
            {"error":{"code":401,"message":"Invalid Credentials","errors":[{"reason":"authError","message":"Invalid Credentials"}]}}
            """);

    assertThat(failure.issue()).isEqualTo("CHANNEL_LOOKUP_HTTP_ERROR");
    assertThat(failure.httpStatus()).isEqualTo(401);
    assertThat(failure.googleReason()).isEqualTo("authError");
  }
}
