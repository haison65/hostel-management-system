package vn.qlpt.shared.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** AES-256-GCM for the few values the database must not show (NFR-SEC-04). */
@Component
public class Encryption {

  private static final String ALGORITHM = "AES/GCM/NoPadding";
  private static final int KEY_BYTES = 32;
  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final SecretKey key;
  private final SecureRandom random = new SecureRandom();

  /**
   * Without a key the server does not start. A made-up one, as for JWT_SECRET, would be gone after
   * a restart, and with it everything that was encrypted.
   */
  Encryption(@Value("${app.encryption-key}") String base64Key) {
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(base64Key.strip());
    } catch (IllegalArgumentException e) {
      bytes = new byte[0];
    }
    if (bytes.length != KEY_BYTES) {
      throw new IllegalStateException(
          "APP_ENCRYPTION_KEY must be 32 random bytes in base64: openssl rand -base64 32");
    }
    key = new SecretKeySpec(bytes, "AES");
  }

  /** The nonce, then the encrypted text and its tag. */
  public byte[] encrypt(String text) {
    byte[] nonce = new byte[NONCE_BYTES];
    random.nextBytes(nonce);
    byte[] plain = text.getBytes(StandardCharsets.UTF_8);
    byte[] stored = new byte[NONCE_BYTES + plain.length + TAG_BITS / 8];
    System.arraycopy(nonce, 0, stored, 0, NONCE_BYTES);
    try {
      cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(plain, 0, plain.length, stored, NONCE_BYTES);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
    return stored;
  }

  /** Fails if the value was changed or encrypted with another key. */
  public String decrypt(byte[] stored) {
    try {
      byte[] plain =
          cipher(Cipher.DECRYPT_MODE, stored)
              .doFinal(stored, NONCE_BYTES, stored.length - NONCE_BYTES);
      return new String(plain, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Not encrypted with the current APP_ENCRYPTION_KEY", e);
    }
  }

  private Cipher cipher(int mode, byte[] startsWithNonce) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(ALGORITHM);
    cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, startsWithNonce, 0, NONCE_BYTES));
    return cipher;
  }
}
