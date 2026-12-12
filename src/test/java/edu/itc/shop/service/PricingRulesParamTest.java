
package edu.itc.shop.service;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import edu.itc.shop.domain.Money;
import edu.itc.shop.domain.OrderStatus;
import edu.itc.shop.domain.Percent;
import edu.itc.shop.domain.Product;

class PricingRulesParamTest {

    static final TaxTable taxes = TaxTable.load("eu-2026");
    final PricingService pricing = new PricingService(taxes);

    // 1. Test VAT rates using inline CSV data
    @ParameterizedTest(name = "[{index}] {0} → {1} %")
    @CsvSource({
        "DE, 19",
        "FR, 20",
        "IE, 23",
        "'', 0"
    })
    void vatRatePerCountry(String country, int expectedRate) {
        assertEquals(expectedRate, taxes.rateFor(country));
    }

    // 2. Test gross prices using an external CSV file
    @ParameterizedTest
    @CsvFileSource(
        resources = "/fixtures/tax-rates.csv",
        numLinesToSkip = 1,
        emptyValue = ""
    )
    void grossFromCsvFile(String net, String country, String gross) {
        assertEquals(
            Money.of(gross),
            pricing.gross(Money.of(net), country)
        );
    }

    // 3. Test different discount cases
    @ParameterizedTest
    @MethodSource("discountCases")
    void discountIsApplied(Money net, Percent off, Money expected) {
        assertEquals(expected, pricing.discounted(net, off));
    }

    static Stream<Arguments> discountCases() {
        return Stream.of(
            arguments(Money.of("100.00"), Percent.of(0), Money.of("100.00")),
            arguments(Money.of("100.00"), Percent.of(15), Money.of("85.00")),
            arguments(Money.of("0.01"), Percent.of(50), Money.of("0.01")),
            arguments(Money.of("100.00"), Percent.of(100), Money.of("0.00")),
            arguments(Money.of("10.00"), Percent.of(33), Money.of("6.70"))
        );
    }

    // 4. Test null, empty and blank SKUs
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankSkuIsRejected(String sku) {
        assertThrows(
            IllegalArgumentException.class,
            () -> new Product(sku, "Name", 100)
        );
    }

    // 5. Test statuses that cannot be edited
    @ParameterizedTest
    @EnumSource(
        value = OrderStatus.class,
        names = {"PAID", "SHIPPED", "CANCELLED"}
    )
    void closedStatusesAreNotEditable(OrderStatus status) {
        assertFalse(status.isEditable());
    }

    // 6. Test statuses that can be edited
    @ParameterizedTest
    @EnumSource(
        value = OrderStatus.class,
        mode = EnumSource.Mode.EXCLUDE,
        names = {"PAID", "SHIPPED", "CANCELLED"}
    )
    void openStatusesAreEditable(OrderStatus status) {
        assertTrue(status.isEditable());
    }
}
