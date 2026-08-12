package com.srealm.contentstudio.service;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.srealm.contentstudio.domain.*;
import com.srealm.contentstudio.repository.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class YoutubeConnectionServiceTest {
 @Test void validatesOneTimeStatePersistsEncryptedTokensMetadataAndDisconnects(){YoutubeProperties p=new YoutubeProperties("client","secret","http://localhost/callback","http://localhost/settings","a-test-encryption-key-long-enough","Asia/Kolkata",false,1);YoutubeConnectionRepository connections=mock(YoutubeConnectionRepository.class);YoutubeOAuthStateRepository states=mock(YoutubeOAuthStateRepository.class);YoutubeOAuthClient client=mock(YoutubeOAuthClient.class);AtomicReference<YoutubeOAuthState> stateRef=new AtomicReference<>();AtomicReference<YoutubeConnection> connectionRef=new AtomicReference<>();when(states.save(any())).thenAnswer(i->{stateRef.set(i.getArgument(0));return i.getArgument(0);});when(connections.save(any())).thenAnswer(i->{connectionRef.set(i.getArgument(0));return i.getArgument(0);});when(connections.findById(1L)).thenAnswer(i->Optional.ofNullable(connectionRef.get()));when(client.exchangeCode("code")).thenReturn(new YoutubeOAuthClient.TokenResult("access","refresh",3600,"https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly"));when(client.fetchChannel("access","https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly")).thenReturn(new YoutubeOAuthClient.ChannelResult("UC123","S-Realm"));YoutubeConnectionService service=new YoutubeConnectionService(p,connections,states,client,new YoutubeTokenCipher(p));String url=service.authorize().authorizationUrl();String raw=url.substring(url.indexOf("state=")+6);when(states.findByStateHash(any())).thenReturn(Optional.of(stateRef.get()));var response=service.callback("code",raw);assertThat(response.connected()).isTrue();assertThat(response.channelId()).isEqualTo("UC123");assertThat(connectionRef.get().getAccessToken()).doesNotContain("access");assertThatThrownBy(()->service.callback("code",raw)).hasMessageContaining("already used");service.disconnect();verify(connections).deleteById(1L);}
}
