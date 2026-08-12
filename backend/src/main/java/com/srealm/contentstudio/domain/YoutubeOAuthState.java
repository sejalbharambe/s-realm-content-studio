package com.srealm.contentstudio.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="youtube_oauth_states", indexes=@Index(name="idx_youtube_oauth_state_hash", columnList="state_hash", unique=true))
public class YoutubeOAuthState {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @Column(name="state_hash", nullable=false, length=64, unique=true) private String stateHash;
  @Column(name="expires_at", nullable=false) private Instant expiresAt;
  @Column(name="used_at") private Instant usedAt;
  public Long getId(){return id;} public String getStateHash(){return stateHash;} public void setStateHash(String v){stateHash=v;}
  public Instant getExpiresAt(){return expiresAt;} public void setExpiresAt(Instant v){expiresAt=v;}
  public Instant getUsedAt(){return usedAt;} public void setUsedAt(Instant v){usedAt=v;}
}
