package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @Test
    void calculatesRegularOrderWithoutDiscounts() {
        assertThat(calculateTotal("10", 2, "regular", null)).isEqualTo(new BigDecimal("20.00"));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "vip, 90.00",
        "wholesale, 85.00",
        "NULL, 100.00"
    }, nullValues = "NULL")
    void appliesDiscountForCustomerType(String customerType, String expected) {
        assertThat(calculateTotal("100", 1, customerType, null)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource({
        "unknown, unknown",
        "VIP, save10"
    })
    void ignoresUnknownOrDifferentlyCasedDiscountCodes(String customerType, String coupon) {
        assertThat(calculateTotal("100", 1, customerType, coupon)).isEqualTo(new BigDecimal("100.00"));
    }

    @ParameterizedTest
    @CsvSource({
        "10, 10, 100.00",
        "10, 11, 104.50",
        "100, 11, 1024.10"
    })
    void appliesBulkDiscountOnlyAboveQuantityThreshold(String price, int quantity, String expected) {
        assertThat(calculateTotal(price, quantity, "regular", null)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource({
        "regular, SAVE10, 90.00",
        "regular, SAVE20PERCENT, 80.00",
        "vip, SAVE10, 80.00",
        "wholesale, SAVE10, 75.00",
        "vip, SAVE20PERCENT, 72.00",
        "wholesale, SAVE20PERCENT, 68.00"
    })
    void appliesCouponAfterCustomerDiscount(String customerType, String coupon, String expected) {
        assertThat(calculateTotal("100", 1, customerType, coupon)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource({
        "5, 0.00",
        "10, 0.00",
        "10.01, 0.01"
    })
    void clampsFixedCouponResultToZero(String price, String expected) {
        assertThat(calculateTotal(price, 1, "regular", "SAVE10")).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "-10, 1, regular, NULL, 0.00",
        "10, -1, regular, NULL, 0.00",
        "-10, -1, regular, NULL, 10.00",
        "100, 0, vip, SAVE20PERCENT, 0.00",
        "0, 1, regular, NULL, 0.00"
    }, nullValues = "NULL")
    void preservesBehaviorForZeroAndNegativeInputs(
            String price, int quantity, String customerType, String coupon, String expected) {
        assertThat(calculateTotal(price, quantity, customerType, coupon)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource({
        "999.99, 999.99",
        "1000, 1000.00",
        "1000.01, 980.01"
    })
    void appliesLargeOrderDiscountOnlyAboveThreshold(String price, String expected) {
        assertThat(calculateTotal(price, 1, "regular", null)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "1000, regular, SAVE10, 990.00",
        "1120, vip, NULL, 987.84",
        "1250, regular, SAVE20PERCENT, 1000.00",
        "1250.01, regular, SAVE20PERCENT, 980.01",
        "1200, vip, SAVE10, 1048.60",
        "1200, wholesale, SAVE20PERCENT, 816.00"
    }, nullValues = "NULL")
    void checksLargeOrderThresholdAfterOtherDiscounts(
            String price, String customerType, String coupon, String expected) {
        assertThat(calculateTotal(price, 1, customerType, coupon)).isEqualTo(new BigDecimal(expected));
    }

    @ParameterizedTest
    @CsvSource({
        "0.004, 0.00",
        "0.005, 0.01"
    })
    void roundsHalfUpToTwoDecimalPlaces(String price, String expected) {
        assertThat(calculateTotal(price, 1, "regular", null)).isEqualTo(new BigDecimal(expected));
    }

    @Test
    void appliesBulkDiscountToEachLineBeforeCombiningLines() {
        BigDecimal total = calculator.calculateOrderTotal(List.of(
                new PricingCalculator.LineItem(new BigDecimal("10"), 11),
                new PricingCalculator.LineItem(new BigDecimal("20"), 10)), "regular", null);

        assertThat(total).isEqualTo(new BigDecimal("304.50"));
    }

    @Test
    void doesNotApplyBulkDiscountToCombinedQuantity() {
        BigDecimal total = calculator.calculateOrderTotal(List.of(
                new PricingCalculator.LineItem(new BigDecimal("10"), 6),
                new PricingCalculator.LineItem(new BigDecimal("10"), 6)), "regular", null);

        assertThat(total).isEqualTo(new BigDecimal("120.00"));
    }

    @Test
    void roundsOnceAfterSummingLines() {
        BigDecimal total = calculator.calculateOrderTotal(List.of(
                new PricingCalculator.LineItem(new BigDecimal("0.005"), 1),
                new PricingCalculator.LineItem(new BigDecimal("0.005"), 1)), "regular", null);

        assertThat(total).isEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void returnsZeroForAnEmptyOrderEvenWithAFixedCoupon() {
        assertThat(calculator.calculateOrderTotal(List.of(), null, "SAVE10"))
                .isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void rejectsMissingItemsOrPrices() {
        assertThatNullPointerException().isThrownBy(() ->
                calculator.calculateOrderTotal(null, "regular", null));
        assertThatNullPointerException().isThrownBy(() ->
                calculator.calculateOrderTotal(List.of(new PricingCalculator.LineItem(null, 1)), "regular", null));
    }

    @ParameterizedTest
    @CsvSource({
        "SAVE10, 1088.29",
        "SAVE20PERCENT, 896.40"
    })
    void appliesLargeOrderDiscountBasedOnTotalAfterAllOtherDiscounts(String coupon, String expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(
                new PricingCalculator.LineItem(new BigDecimal("100"), 11),
                new PricingCalculator.LineItem(new BigDecimal("200"), 1)), "vip", coupon);

        assertThat(total).isEqualTo(new BigDecimal(expected));
    }

    private BigDecimal calculateTotal(String price, int quantity, String customerType, String coupon) {
        return calculator.calculateOrderTotal(
                List.of(new PricingCalculator.LineItem(new BigDecimal(price), quantity)), customerType, coupon);
    }

}
