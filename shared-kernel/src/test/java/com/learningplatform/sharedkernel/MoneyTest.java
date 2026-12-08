package com.learningplatform.sharedkernel;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 11.3: prices are in Ugandan shillings (UGX), which have no fractional unit. */
class MoneyTest {

    private static final Currency UGX = Currency.getInstance("UGX");

    @Test
    void ugandanShillingsCannotHaveAFractionalPart() {
        assertThrows(IllegalArgumentException.class, () -> new Money(new BigDecimal("1000.50"), UGX));
    }

    @Test
    void equalAmountsAreEqualWhateverTheirWrittenScale() {
        assertEquals(Money.of(1000, "UGX"), new Money(new BigDecimal("1000.00"), UGX));
    }

    @Test
    void addsAmountsOfTheSameCurrency() {
        assertEquals(Money.of(3000, "UGX"), Money.of(1000, "UGX").plus(Money.of(2000, "UGX")));
    }

    @Test
    void refusesToAddDifferentCurrencies() {
        assertThrows(IllegalArgumentException.class, () -> Money.of(1000, "UGX").plus(Money.of(10, "KES")));
    }

    @Test
    void onlyAmountsAboveZeroArePositive() {
        assertFalse(Money.zero(UGX).isPositive());
        assertTrue(Money.of(1, "UGX").isPositive());
    }
}
