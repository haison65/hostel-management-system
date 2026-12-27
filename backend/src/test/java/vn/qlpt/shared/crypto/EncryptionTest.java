package vn.qlpt.shared.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** NFR-SEC-04 */
class EncryptionTest {

  private static final String TEXT = "001204012345";

  private static Encryption withKeyOf(int fill) {
    byte[] key = new byte[32];
    Arrays.fill(key, (byte) fill);
    return new Encryption(Base64.getEncoder().encodeToString(key));
  }

  private final Encryption encryption = withKeyOf(1);

  @Test
  void NFRSEC04_onlyTheKeyBringsTheTextBack() {
    byte[] stored = encryption.encrypt(TEXT);

    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain(TEXT);
    assertThat(encryption.decrypt(stored)).isEqualTo(TEXT);
    assertThatThrownBy(() -> withKeyOf(2).decrypt(stored)).isInstanceOf(RuntimeException.class);
  }

  /** Otherwise the database would show which two people have the same number. */
  @Test
  void NFRSEC04_equalTextsLookDifferent() {
    assertThat(encryption.encrypt(TEXT)).isNotEqualTo(encryption.encrypt(TEXT));
  }

  @Test
  void NFRSEC04_aChangedValueIsNoticed() {
    byte[] stored = encryption.encrypt(TEXT);
    stored[stored.length - 1] ^= 1;

    assertThatThrownBy(() -> encryption.decrypt(stored)).isInstanceOf(RuntimeException.class);
  }

  /** A made-up key would lose every secret at the next restart, so the server does not start. */
  @ParameterizedTest
  @ValueSource(strings = {"", "not base64!", "AAAAAAAAAAAAAAAAAAAAAA=="})
  void NFRSEC04_aMissingOrBrokenKeyStopsTheServer(String key) {
    assertThatThrownBy(() -> new Encryption(key))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("APP_ENCRYPTION_KEY");
  }
}
