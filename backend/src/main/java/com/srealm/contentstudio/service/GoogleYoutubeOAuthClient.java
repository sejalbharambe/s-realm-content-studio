package com.srealm.contentstudio.service;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import com.srealm.contentstudio.service.exception.YoutubeChannelLookupException;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClient;

@Component
public class GoogleYoutubeOAuthClient implements YoutubeOAuthClient {
  private static final Logger LOGGER = LoggerFactory.getLogger(GoogleYoutubeOAuthClient.class);
  private static final String CHANNELS_BASE_URL = "https://www.googleapis.com/youtube/v3/channels";
  private static final Set<String> INSUFFICIENT_SCOPE_REASONS =
      Set.of("insufficientpermissions", "insufficientauthscopes", "forbidden");
  private static final Set<String> YOUTUBE_API_DISABLED_REASONS =
      Set.of("accessnotconfigured", "servicedisabled", "youtubesignuprequired");

  private final YoutubeProperties p; private final RestClient http=RestClient.create();
  public GoogleYoutubeOAuthClient(YoutubeProperties p){this.p=p;}
  public TokenResult exchangeCode(String code){try{return token("authorization_code",form->form.add("code",code));}catch(YoutubePublishingException e){throw e;}catch(Exception e){throw new YoutubePublishingException("YouTube OAuth token exchange failed",e);} }
  public TokenResult refreshAccessToken(String refreshToken){try{return token("refresh_token",form->form.add("refresh_token",refreshToken));}catch(YoutubePublishingException e){throw e;}catch(Exception e){throw new YoutubePublishingException("YouTube OAuth refresh failed",e);} }
  public ChannelResult fetchChannel(String token){return fetchChannel(token, null);}
  public ChannelResult fetchChannel(String token, String grantedScopes){try{JsonNode body=http.get().uri(channelLookupUri()).headers(h->h.setBearerAuth(token)).retrieve().body(JsonNode.class);return channelFromBody(body);}catch(YoutubeChannelLookupException e){throw e;}catch(RestClientResponseException e){ChannelLookupDiagnostics diagnostics=channelLookupDiagnostics(token,grantedScopes,e);logChannelLookupFailure(diagnostics,e);throw channelLookupFailure(e.getRawStatusCode(),safeBody(e),e,diagnostics);}catch(Exception e){throw new YoutubeChannelLookupException("CHANNEL_LOOKUP_HTTP_ERROR","Unable to read YouTube channel metadata",-1,null,e);} }
  static ChannelResult channelFromBody(JsonNode body){JsonNode items=body==null?null:body.path("items");JsonNode item=items==null||!items.isArray()||items.isEmpty()?null:items.get(0);if(item==null||item.isMissingNode())throw new YoutubeChannelLookupException("NO_CHANNEL_FOUND","No YouTube channel was found for the authorized Google account.",200,null);String id=item.path("id").asText("");String title=item.path("snippet").path("title").asText("");if(id.isBlank()||title.isBlank())throw new YoutubeChannelLookupException("NO_CHANNEL_FOUND","No YouTube channel was found for the authorized Google account.",200,null);return new ChannelResult(id,title);}
  static YoutubeChannelLookupException channelLookupFailure(int statusCode,String responseBody){return channelLookupFailure(statusCode,responseBody,null);}
  static YoutubeChannelLookupException channelLookupFailure(int statusCode,String responseBody,Throwable cause){LookupError error=parseLookupError(statusCode,responseBody);String issue=classifyLookupIssue(error);String message=safeLookupMessage(issue,error);return cause==null?new YoutubeChannelLookupException(issue,message,statusCode,error.reason()):new YoutubeChannelLookupException(issue,message,statusCode,error.reason(),cause);}
  static YoutubeChannelLookupException channelLookupFailure(int statusCode,String responseBody,Throwable cause,ChannelLookupDiagnostics diagnostics){LookupError error=parseLookupError(statusCode,responseBody);String issue=classifyLookupIssue(error);String message=safeLookupMessage(issue,error);return cause==null?new YoutubeChannelLookupException(issue,message,statusCode,error.reason()):new YoutubeChannelLookupException(issue,message,statusCode,error.reason(),cause);}
  static LookupError parseLookupError(int statusCode,String responseBody){String reason=null;String message=null;String code=null;String domain=null;if(responseBody!=null&&!responseBody.isBlank()){try{JsonNode root=new ObjectMapper().readTree(responseBody);JsonNode error=root.path("error");if(error.isObject()){code=error.path("code").isInt()?String.valueOf(error.path("code").asInt()):null;message=text(error,"message");JsonNode errors=error.path("errors");if(errors.isArray()&&!errors.isEmpty()){JsonNode first=errors.get(0);reason=text(first,"reason");domain=text(first,"domain");if(message==null)message=text(first,"message");}}}catch(Exception ignored){}}return new LookupError(statusCode,code,reason,message,domain);}
  static String classifyLookupIssue(LookupError error){String reason=normalize(error.reason());if(error.statusCode()==200)return "NO_CHANNEL_FOUND";if(error.statusCode()==403){if(INSUFFICIENT_SCOPE_REASONS.contains(reason))return "INSUFFICIENT_SCOPE";if(YOUTUBE_API_DISABLED_REASONS.contains(reason))return "YOUTUBE_API_DISABLED";}if(error.statusCode()==401)return "CHANNEL_LOOKUP_HTTP_ERROR";if(YOUTUBE_API_DISABLED_REASONS.contains(reason))return "YOUTUBE_API_DISABLED";if(INSUFFICIENT_SCOPE_REASONS.contains(reason))return "INSUFFICIENT_SCOPE";return "CHANNEL_LOOKUP_HTTP_ERROR";}
  static String safeLookupMessage(String issue,LookupError error){return switch(issue){case "NO_CHANNEL_FOUND"->"No YouTube channel was found for the authorized Google account.";case "INSUFFICIENT_SCOPE"->"YouTube authorization is missing the channel lookup permissions.";case "YOUTUBE_API_DISABLED"->"YouTube Data API v3 is not enabled for the Google Cloud project.";default->"Unable to read YouTube channel metadata";};}
  private TokenResult token(String grantType, java.util.function.Consumer<LinkedMultiValueMap<String,String>> customizer){var form=new LinkedMultiValueMap<String,String>();customizer.accept(form);form.add("client_id",p.clientId());form.add("client_secret",p.clientSecret());form.add("redirect_uri",p.redirectUri());form.add("grant_type",grantType);JsonNode body=http.post().uri("https://oauth2.googleapis.com/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);if(body==null||!body.hasNonNull("access_token"))throw new YoutubePublishingException("Google did not return an access token");return new TokenResult(body.path("access_token").asText(),body.path("refresh_token").isMissingNode()?null:body.path("refresh_token").asText(null),body.path("expires_in").asLong(3600),body.path("scope").asText(null));}
  private static String safeBody(RestClientResponseException e){try{return e.getResponseBodyAsString(StandardCharsets.UTF_8);}catch(Exception ignored){return null;}}
  private static String text(JsonNode node,String field){return node!=null&&node.hasNonNull(field)?node.get(field).asText(null):null;}
  private static String normalize(String value){return value==null?"":value.toLowerCase();}
  private ChannelLookupDiagnostics channelLookupDiagnostics(String token, String grantedScopes, RestClientResponseException e){String contentType=e.getResponseHeaders()==null?null:e.getResponseHeaders().getFirst(HttpHeaders.CONTENT_TYPE);LookupError error=parseLookupError(e.getRawStatusCode(),safeBody(e));boolean bearerAttached=token!=null&&!token.isBlank();List<String> scopes=grantedScopes==null||grantedScopes.isBlank()?List.of():List.of(grantedScopes.split("\\s+"));return new ChannelLookupDiagnostics(channelLookupUri().toString(),bearerAttached,contentType,scopes,error.code(),error.reason(),error.domain(),error.message(),e.getRawStatusCode());}
  private void logChannelLookupFailure(ChannelLookupDiagnostics diagnostics, RestClientResponseException e){if(diagnostics==null)return;LOGGER.warn("YouTube channel lookup failed status={} googleCode={} googleReason={} googleDomain={} googleMessage={} contentType={} bearerAttached={} scopes={} requestUrl={}",diagnostics.statusCode(),diagnostics.code(),diagnostics.reason(),diagnostics.domain(),diagnostics.message(),diagnostics.contentType(),diagnostics.bearerAttached(),diagnostics.scopes(),diagnostics.requestUrl(),e);}
  static URI channelLookupUri(){return org.springframework.web.util.UriComponentsBuilder.fromHttpUrl(CHANNELS_BASE_URL).queryParam("part","id,snippet").queryParam("mine","true").build(true).toUri();}
  static record LookupError(int statusCode,String code,String reason,String message,String domain){}
  static record ChannelLookupDiagnostics(String requestUrl,boolean bearerAttached,String contentType,List<String> scopes,String code,String reason,String domain,String message,int statusCode){}
}
