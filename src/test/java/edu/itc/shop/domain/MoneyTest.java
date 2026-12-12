
package edu.itc.shop.domain;

import java.math.BigDecimal;
import java.util.Currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Money")
class MoneyTest {

    @Test
    @DisplayName("of() keeps two decimal places")
    void ofKeepsScale() {
        Money money = Money.of("10.00");

        assertEquals(2, money.amount().scale());
        assertEquals(new BigDecimal("10.00"), money.amount());
    }

    @Test
    @DisplayName("plus() adds two amounts")
    void addsTwoAmounts() {
        Money first = Money.of("10.00");
        Money second = Money.of("5.50");

        assertEquals(Money.of("15.50"), first.plus(second));
    }

    @Test
    @DisplayName("times() multiplies the amount")
    void multipliesAmount() {
        Money money = Money.of("10.00");

        assertEquals(Money.of("30.00"), money.times(3));
    }

    @Test
    @DisplayName("negative amounts are rejected")
    void negativeAmountIsRejected() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> Money.of("-1.00")
        );

        assertTrue(exception.getMessage().contains("negative"));
    }

    @Test
    @DisplayName("adding different currencies is rejected")
    void differentCurrenciesCannotBeAdded() {
        Money euro = Money.of("10.00");
        Money dollar = new Money(
                new BigDecimal("5.00"),
                Currency.getInstance("USD")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> euro.plus(dollar)
        );
    }

    @Nested
    @DisplayName("rounding")
    class Rounding {

        @Test
        @DisplayName("rounds half-up to two decimal places")
        void roundsHalfUp() {
            Money money = Money.of("10.005");

            assertEquals(Money.of("10.01"), money);
        }

        @Test
        @DisplayName("applies a 15 percent discount")
        void appliesPercentOff() {
            Money original = Money.of("100.00");

            Money discounted = original.percentOff(Percent.of(15));

            assertEquals(Money.of("85.00"), discounted);
        }
    }
}
