package com.srealm.contentstudio.service;

import com.srealm.contentstudio.api.dto.*;
import com.srealm.contentstudio.domain.*;
import com.srealm.contentstudio.repository.*;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class YoutubeConnectionService {
  private final YoutubeProperties p; private final YoutubeConnectionRepository connections; private final YoutubeOAuthStateRepository states; private final YoutubeOAuthClient client; private final YoutubeTokenCipher cipher; private final SecureRandom random=new SecureRandom();
  public YoutubeConnectionService(YoutubeProperties p,YoutubeConnectionRepository connections,YoutubeOAuthStateRepository states,YoutubeOAuthClient client,YoutubeTokenCipher cipher){this.p=p;this.connections=connections;this.states=states;this.client=client;this.cipher=cipher;}
  @Transactional(readOnly=true) public YoutubeConnectionResponse get(){return connections.findById(1L).map(c->new YoutubeConnectionResponse(true,p.configured(),c.getChannelName(),c.getChannelId(),c.getConnectedAt(),hasUploadScope(c),!hasUploadScope(c),p.publishingEnabled())).orElse(new YoutubeConnectionResponse(false,p.configured(),null,null,null,false,false,p.publishingEnabled()));}
  @Transactional public YoutubeAuthorizationResponse authorize(){requireConfigured();byte[] value=new byte[32];random.nextBytes(value);String raw=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value);YoutubeOAuthState state=new YoutubeOAuthState();state.setStateHash(hash(raw));state.setExpiresAt(Instant.now().plus(Duration.ofMinutes(10)));states.save(state);String url=UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth").queryParam("client_id",p.clientId()).queryParam("redirect_uri",p.redirectUri()).queryParam("response_type","code").queryParam("scope","https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly").queryParam("access_type","offline").queryParam("include_granted_scopes","true").queryParam("prompt","consent").queryParam("state",raw).build().encode().toUriString();return new YoutubeAuthorizationResponse(url);}
  @Transactional public YoutubeConnectionResponse callback(String code,String rawState){requireConfigured();if(code==null||code.isBlank()||rawState==null||rawState.isBlank())throw new YoutubePublishingException("OAuth callback is missing code or state");YoutubeOAuthState state=states.findByStateHash(hash(rawState)).orElseThrow(()->new YoutubePublishingException("OAuth state is invalid"));if(state.getUsedAt()!=null||state.getExpiresAt().isBefore(Instant.now()))throw new YoutubePublishingException("OAuth state is expired or already used");state.setUsedAt(Instant.now());states.save(state);var token=client.exchangeCode(code);var channel=client.fetchChannel(token.accessToken(),token.scope());YoutubeConnection connection=connections.findById(1L).orElseGet(YoutubeConnection::new);connection.setId(1L);connection.setChannelId(channel.id());connection.setChannelName(channel.name());connection.setAccessToken(cipher.encrypt(token.accessToken()));if(token.refreshToken()!=null)connection.setRefreshToken(cipher.encrypt(token.refreshToken()));connection.setGrantedScopes(token.scope());connection.setAccessTokenExpiresAt(Instant.now().plusSeconds(token.expiresInSeconds()));connection.setConnectedAt(Instant.now());connections.save(connection);return get();}
  @Transactional public void disconnect(){connections.deleteById(1L);}
  public String frontendSettingsUri(){return p.frontendSettingsUri()==null||p.frontendSettingsUri().isBlank()?"http://localhost:9000/settings":p.frontendSettingsUri();}
  private void requireConfigured(){if(!p.configured())throw new YoutubePublishingException("YouTube OAuth is not configured on the backend");}
  private boolean hasUploadScope(YoutubeConnection connection){String scopes=connection.getGrantedScopes();return scopes!=null&&scopes.contains("https://www.googleapis.com/auth/youtube.upload");}
  private static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
