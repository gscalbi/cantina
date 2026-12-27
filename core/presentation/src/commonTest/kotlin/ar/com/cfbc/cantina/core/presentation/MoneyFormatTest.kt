package ar.com.cfbc.cantina.core.presentation

import ar.com.cfbc.cantina.core.domain.Money
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class MoneyFormatTest {
    @Test
    fun wholePesosHaveThousandsDots() {
        assertThat(Money(980_000).format()).isEqualTo("$\u00A09.800")
        assertThat(Money(160_000).format()).isEqualTo("$\u00A01.600")
        assertThat(Money(123_456_700).format()).isEqualTo("$\u00A01.234.567")
    }

    @Test
    fun centsShowAfterComma() {
        assertThat(Money(50).format()).isEqualTo("$\u00A00,50")
        assertThat(Money(100_005).format()).isEqualTo("$\u00A01.000,05")
    }

    @Test
    fun zeroIsZeroPesos() {
        assertThat(Money.Zero.format()).isEqualTo("$\u00A00")
    }
}
