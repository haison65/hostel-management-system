package vn.qlpt.property;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The banks that can receive a VietQR transfer, from banks.json. */
@Component
class Banks {

  record Bank(String bin, String shortName, String name) {}

  private final List<Bank> all;

  Banks(@Value("classpath:banks.json") Resource file, JsonMapper json) throws IOException {
    try (InputStream in = file.getInputStream()) {
      all = json.readValue(in, new TypeReference<List<Bank>>() {});
    }
  }

  List<Bank> all() {
    return all;
  }

  Optional<Bank> find(String bin) {
    return all.stream().filter(bank -> bank.bin().equals(bin)).findFirst();
  }
}
