package vn.qlpt.property;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Warns about a flat electricity price that may be against the rules, but allows it (BR-24). */
@Component
class ElectricityPriceWarning {

  private final BigDecimal threshold;
  private final String message;

  ElectricityPriceWarning(@Value("${app.electricity-warn-price}") BigDecimal threshold) {
    this.threshold = threshold;
    String amount =
        new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.of("vi", "VN")))
            .format(threshold);
    this.message =
        "Cao hơn %s đồng/kWh, mức có thể vượt giá nhà nước quy định cho người thuê nhà. Hãy kiểm tra lại"
            .formatted(amount);
  }

  /** The text to show next to the price, or null. */
  String of(OfferedService service, PriceTerms terms) {
    boolean high =
        service.isElectricity()
            && terms.model() == PriceModel.FLAT
            && terms.unitPrice().compareTo(threshold) > 0;
    return high ? message : null;
  }
}
