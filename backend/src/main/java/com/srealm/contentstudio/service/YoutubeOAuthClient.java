package com.srealm.contentstudio.service;
public interface YoutubeOAuthClient {
  TokenResult exchangeCode(String code);
  TokenResult refreshAccessToken(String refreshToken);
  ChannelResult fetchChannel(String accessToken);
  default ChannelResult fetchChannel(String accessToken, String grantedScopes) {
    return fetchChannel(accessToken);
  }
  record TokenResult(String accessToken,String refreshToken,long expiresInSeconds,String scope){}
  record ChannelResult(String id,String name){}
}
