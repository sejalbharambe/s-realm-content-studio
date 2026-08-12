package com.srealm.contentstudio.api.controller;
import com.srealm.contentstudio.api.dto.*;
import com.srealm.contentstudio.service.*;
import com.srealm.contentstudio.service.exception.YoutubeChannelLookupException;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController @RequestMapping("/api/youtube")
public class YoutubeController {
 private static final Logger LOGGER = LoggerFactory.getLogger(YoutubeController.class);
 private final YoutubeConnectionService connection; private final YoutubePublishingSettingsService settings;
 public YoutubeController(YoutubeConnectionService c,YoutubePublishingSettingsService s){connection=c;settings=s;}
 @GetMapping("/connection") public YoutubeConnectionResponse connection(){return connection.get();}
 @GetMapping("/oauth/authorize") public YoutubeAuthorizationResponse authorize(){return connection.authorize();}
 @GetMapping("/oauth/callback") public ResponseEntity<Void> callback(@RequestParam(required=false) String code,@RequestParam(required=false) String state,@RequestParam(required=false) String error){String result="connected";String stage=null;String issue=null;try{if(error!=null)throw new YoutubePublishingException("Google authorization was not completed: "+error);connection.callback(code,state);}catch(RuntimeException e){result="error";stage=callbackStage(e);issue=callbackIssue(e);LOGGER.warn("YouTube OAuth callback failed at stage {} issue {}",stage,issue,e);}UriComponentsBuilder target=UriComponentsBuilder.fromUriString(connection.frontendSettingsUri()).queryParam("youtube",result);if(stage!=null)target.queryParam("youtubeStage",stage);if(issue!=null)target.queryParam("youtubeIssue",issue);return ResponseEntity.status(302).location(target.build().toUri()).build();}
 @DeleteMapping("/connection") public ResponseEntity<Void> disconnect(){connection.disconnect();return ResponseEntity.noContent().build();}
 @GetMapping("/settings") public YoutubePublishingSettingsResponse settings(){return settings.get();}
 @PutMapping("/settings") public YoutubePublishingSettingsResponse update(@Valid @RequestBody YoutubePublishingSettingsRequest request){return settings.update(request);}

 private static String callbackStage(RuntimeException exception){
  if(exception instanceof YoutubeChannelLookupException) return "channel_lookup";
  String message = exception.getMessage();
  String text = message==null?"":message.toLowerCase();
  if(text.contains("oauth state")) return "oauth_state";
  if(text.contains("code or state")) return "oauth_request";
  if(text.contains("token exchange")) return "token_exchange";
  if(text.contains("refresh")) return "token_refresh";
  if(text.contains("accessible youtube channel") || text.contains("read youtube channel metadata")) return "channel_lookup";
  if(text.contains("protect youtube credentials") || text.contains("encryption") || text.contains("gcm")) return "token_encryption";
  if(text.contains("persist") || text.contains("constraint") || text.contains("duplicate key") || text.contains("data integrity")) return "persistence";
  if(text.contains("not configured")) return "configuration";
  return "unknown";
 }

 private static String callbackIssue(RuntimeException exception){
  if(exception instanceof YoutubeChannelLookupException lookup){return lookup.issue();}
  String text = exception.getMessage();
  if(text==null) return null;
  String lower=text.toLowerCase();
  if(lower.contains("token exchange")) return "TOKEN_EXCHANGE_FAILED";
  if(lower.contains("oauth state")) return "OAUTH_STATE_ERROR";
  if(lower.contains("protect youtube credentials") || lower.contains("encryption") || lower.contains("gcm")) return "TOKEN_ENCRYPTION_ERROR";
  if(lower.contains("persist") || lower.contains("constraint") || lower.contains("duplicate key") || lower.contains("data integrity")) return "PERSISTENCE_ERROR";
  return null;
 }
}
