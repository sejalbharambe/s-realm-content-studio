package com.srealm.contentstudio.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name = "youtube_connections")
public class YoutubeConnection {
  @Id private Long id = 1L;
  @Column(name="channel_id", nullable=false) private String channelId;
  @Column(name="channel_name", nullable=false) private String channelName;
  @Column(name="access_token", nullable=false, length=4096) private String accessToken;
  @Column(name="refresh_token", length=4096) private String refreshToken;
  @Column(name="granted_scopes", length=4096) private String grantedScopes;
  @Column(name="access_token_expires_at") private Instant accessTokenExpiresAt;
  @Column(name="connected_at", nullable=false) private Instant connectedAt;
  @Column(name="updated_at", nullable=false) private Instant updatedAt;
  @PrePersist void create(){ Instant now=Instant.now(); if(connectedAt==null) connectedAt=now; updatedAt=now; }
  @PreUpdate void update(){ updatedAt=Instant.now(); }
  public Long getId(){return id;} public void setId(Long v){id=v;}
  public String getChannelId(){return channelId;} public void setChannelId(String v){channelId=v;}
  public String getChannelName(){return channelName;} public void setChannelName(String v){channelName=v;}
  public String getAccessToken(){return accessToken;} public void setAccessToken(String v){accessToken=v;}
  public String getRefreshToken(){return refreshToken;} public void setRefreshToken(String v){refreshToken=v;}
  public String getGrantedScopes(){return grantedScopes;} public void setGrantedScopes(String v){grantedScopes=v;}
  public Instant getAccessTokenExpiresAt(){return accessTokenExpiresAt;} public void setAccessTokenExpiresAt(Instant v){accessTokenExpiresAt=v;}
  public Instant getConnectedAt(){return connectedAt;} public void setConnectedAt(Instant v){connectedAt=v;}
  public Instant getUpdatedAt(){return updatedAt;}
}
