package vn.qlpt.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The key of this server, from JWT_SECRET. */
@Component
class SigningKey {

  private static final Logger log = LoggerFactory.getLogger(SigningKey.class);
  private static final String ALGORITHM = "HmacSHA256";

  private final SecretKey key;

  SigningKey(@Value("${app.jwt-secret}") String secret) {
    byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length == 0) {
      // Safe, unlike a default written in the repository. Users stay logged in after a restart,
      // because refresh tokens do not depend on this key; emails that wait to be sent do.
      log.warn("JWT_SECRET is not set, using a random key until the next restart");
      bytes = new byte[64];
      new SecureRandom().nextBytes(bytes);
    } else if (bytes.length < 32) {
      throw new IllegalStateException("JWT_SECRET must have at least 32 bytes");
    }
    key = new SecretKeySpec(bytes, ALGORITHM);
  }

  SecretKey key() {
    return key;
  }

  byte[] hmac(String text) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
