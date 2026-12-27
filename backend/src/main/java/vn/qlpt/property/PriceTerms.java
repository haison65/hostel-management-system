package vn.qlpt.property;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.qlpt.shared.error.InvalidFieldException;

/** What a price says: from which day, and how much. */
record PriceTerms(
    LocalDate effectiveFrom, PriceModel model, BigDecimal unitPrice, List<PriceTier> tiers) {

  /**
   * Checks what concerns more than one field.
   *
   * @param path where the price is in the request, for example "price." or ""
   */
  void check(String path, OfferedService service) {
    switch (model) {
      case FLAT -> {
        require(unitPrice != null, path + "unitPrice", "Không được để trống");
        require(tiers == null, path + "tiers", "Giá một mức không có bậc thang");
      }
      case TIERED -> {
        require(service.isElectricity(), path + "model", "Chỉ điện có giá bậc thang");
        require(unitPrice == null, path + "unitPrice", "Giá bậc thang không có đơn giá chung");
        checkTiers(path + "tiers");
      }
    }
  }

  private void checkTiers(String path) {
    require(tiers != null && !tiers.isEmpty(), path, "Cần ít nhất một bậc");
    require(tiers.getLast().upTo() == null, path, "Bậc cuối không có giới hạn");
    BigDecimal previous = BigDecimal.ZERO;
    for (PriceTier tier : tiers.subList(0, tiers.size() - 1)) {
      require(
          tier.upTo() != null && tier.upTo().compareTo(previous) > 0,
          path,
          "Giới hạn của mỗi bậc phải lớn hơn bậc trước");
      previous = tier.upTo();
    }
  }

  private static void require(boolean condition, String field, String message) {
    if (!condition) {
      throw new InvalidFieldException(field, message);
    }
  }

  Map<String, Object> forAudit() {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("effectiveFrom", effectiveFrom.toString());
    data.put("model", model.name());
    if (model == PriceModel.FLAT) {
      data.put("unitPrice", unitPrice);
    } else {
      data.put("tiers", tiers);
    }
    return data;
  }
}
