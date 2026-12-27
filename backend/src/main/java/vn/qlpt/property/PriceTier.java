package vn.qlpt.property;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/**
 * One step of a tiered price, stored as in SRS appendix E.
 *
 * @param upTo the last unit of this tier for four people (BR-08), null for the last tier
 */
record PriceTier(
    @Positive @Digits(integer = 10, fraction = 2) BigDecimal upTo,
    @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price) {}
