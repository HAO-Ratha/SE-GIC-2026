
package edu.itc.shop.util;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import edu.itc.shop.domain.Money;

@ExtendWith(MockitoExtension.class)
class MoneyFormatterSpyTest {

    @Spy
    MoneyFormatter formatter = new MoneyFormatter(Locale.GERMANY);

    @Test
    void spyUsesRealFormattingAndCanBePartiallyStubbed() {

        // Real method call
        String formatted = formatter.format(Money.of("49.90"));

        assertThat(formatted).isEqualTo("49,90 €");

        // Change only this particular call
        doReturn("n/a").when(formatter).format(Money.ZERO);

        assertThat(formatter.format(Money.ZERO)).isEqualTo("n/a");

        // Verify that format was called twice
        verify(formatter, times(2)).format(any(Money.class));
    }
}
