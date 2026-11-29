package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PricingCalculator {
    private static final int BULK_QUANTITY_THRESHOLD = 10;
    private static final BigDecimal BULK_QUANTITY_DISCOUNT = new BigDecimal("0.95");

    private static final Map<String, BigDecimal> CUSTOMER_DISCOUNTS = Map.of(
            "vip", new BigDecimal("0.90"),
            "wholesale", new BigDecimal("0.85")
    );

    private static final Map<String, BigDecimal> COUPON_FIXED_DISCOUNT = Map.of(
            "SAVE10", new BigDecimal("10")
    );

    private static final Map<String, BigDecimal> COUPON_PERCENT_DISCOUNT = Map.of(
            "SAVE20PERCENT", new BigDecimal("0.80")
    );

    private static final BigDecimal LARGE_ORDER_THRESHOLD = new BigDecimal("1000");
    private static final BigDecimal LARGE_ORDER_DISCOUNT = new BigDecimal("0.98");

    private static final int SCALE = 2;

    public record LineItem(BigDecimal price, int quantity) {
    }

    public BigDecimal calculateOrderTotal(List<LineItem> items, String customerType, String couponCode) {
        BigDecimal total = calculateItemsSubtotal(items);

        total = applyMultiplier(total, findDiscount(CUSTOMER_DISCOUNTS, customerType));
        total = applyFixedDiscount(total, findDiscount(COUPON_FIXED_DISCOUNT, couponCode));
        total = applyMultiplier(total, findDiscount(COUPON_PERCENT_DISCOUNT, couponCode));

        total = clampToZero(total);

        if (total.compareTo(LARGE_ORDER_THRESHOLD) > 0) {
            total = applyMultiplier(total, LARGE_ORDER_DISCOUNT);
        }

        return total.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateItemsSubtotal(List<LineItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (LineItem item : items) {
            BigDecimal linePrice = item.price()
                    .multiply(BigDecimal.valueOf(item.quantity()));

            if (item.quantity() > BULK_QUANTITY_THRESHOLD) {
                linePrice = applyMultiplier(linePrice, BULK_QUANTITY_DISCOUNT);
            }
            total = total.add(linePrice);
        }
        return total;
    }
    private BigDecimal findDiscount(Map<String, BigDecimal> discounts, String code) {
        return code == null ? null : discounts.get(code);
    }

    private BigDecimal applyMultiplier(BigDecimal value, BigDecimal multiplier) {
        return multiplier == null ? value : value.multiply(multiplier);
    }
    private BigDecimal applyFixedDiscount(BigDecimal value, BigDecimal discount) {
        return discount == null ? value : value.subtract(discount);
    }

    private BigDecimal clampToZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }
}
