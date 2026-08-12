package com.srealm.contentstudio.service;
import com.srealm.contentstudio.service.exception.YoutubePublishingException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class YoutubeTokenCipher {
  private final YoutubeProperties properties; private final SecureRandom random=new SecureRandom();
  public YoutubeTokenCipher(YoutubeProperties properties){this.properties=properties;}
  public String encrypt(String value){ if(value==null) return null; requireKey(); try{byte[] iv=new byte[12];random.nextBytes(iv);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(),new GCMParameterSpec(128,iv));byte[] encrypted=c.doFinal(value.getBytes(StandardCharsets.UTF_8));byte[] all=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,all,0,iv.length);System.arraycopy(encrypted,0,all,iv.length,encrypted.length);return Base64.getEncoder().encodeToString(all);}catch(GeneralSecurityException e){throw new YoutubePublishingException("Unable to protect YouTube credentials",e);} }
  public String decrypt(String value){ if(value==null) return null; requireKey(); try{byte[] all=Base64.getDecoder().decode(value);byte[] iv=java.util.Arrays.copyOfRange(all,0,12);byte[] encrypted=java.util.Arrays.copyOfRange(all,12,all.length);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv));return new String(c.doFinal(encrypted),StandardCharsets.UTF_8);}catch(Exception e){throw new YoutubePublishingException("Unable to read protected YouTube credentials",e);} }
  private SecretKeySpec key() throws NoSuchAlgorithmException{return new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(properties.tokenEncryptionKey().getBytes(StandardCharsets.UTF_8)),"AES");}
  private void requireKey(){if(properties.tokenEncryptionKey()==null||properties.tokenEncryptionKey().length()<16)throw new YoutubePublishingException("YOUTUBE_TOKEN_ENCRYPTION_KEY must contain at least 16 characters");}
}
