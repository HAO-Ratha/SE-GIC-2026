
package edu.itc.shop.service;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import edu.itc.shop.domain.Money;

@DisplayName("Pricing Service")
class PricingServiceTest {

    private static TaxTable taxes;

    private PricingService pricing;

    @BeforeAll
    static void loadTaxTable() {
        taxes = TaxTable.load("eu-2026");
    }

    @BeforeEach
    void setUp() {
        pricing = new PricingService(taxes);
    }

    @AfterEach
    void tearDown() {
        pricing = null;
    }

    @Test
    @DisplayName("calculates gross price correctly for Germany")
    void calculatesGermanGrossPrice() {

        Money net = Money.of("10.00");

        Money gross = pricing.gross(net, "DE");

        assertAll("gross",
                () -> assertEquals(
                        new BigDecimal("11.90"),
                        gross.amount()
                ),
                () -> assertEquals(
                        Money.EUR,
                        gross.currency()
                ),
                () -> assertEquals(
                        3,
                        pricing.breakdown(net, "DE").size()
                )
        );
    }

    @Nested
    @DisplayName("When country is unknown")
    class WhenCountryIsUnknown {

        @Test
        @DisplayName("throws an exception for an unknown country")
        void throwsExceptionForUnknownCountry() {

            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> pricing.gross(Money.of("10.00"), "XX")
            );

            assertTrue(exception.getMessage().contains("XX"));
        }
    }

    @Test
    @DisplayName("returns the correct price breakdown for France")
    void returnsFrenchPriceBreakdown() {

        List<PriceLine> lines = pricing.breakdown(
                Money.of("100.00"),
                "FR"
        );

        assertThat(lines)
                .extracting(
                        PriceLine::label,
                        PriceLine::amount
                )
                .containsExactly(
                        tuple("net", Money.of("100.00")),
                        tuple("VAT 20 %", Money.of("20.00")),
                        tuple("gross", Money.of("120.00"))
                );
    }
}
