package ar.com.cfbc.cantina.feature.menu.presentation.menu

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.presentation.Agua
import ar.com.cfbc.cantina.feature.menu.presentation.Milanesa
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class MenuUiTest {
    @Test
    fun thePriceIsAStartingPriceOnlyIfAnOptionAddsMoney() {
        val freeOptions =
            Milanesa.optionGroups.map { group ->
                group.copy(options = group.options.map { it.copy(extra = Money.Zero) })
            }

        assertThat(Milanesa.toProductUi().hasExtras).isTrue()
        assertThat(Milanesa.copy(optionGroups = freeOptions).toProductUi().hasExtras).isFalse()
        assertThat(Agua.toProductUi().hasExtras).isFalse()
    }
}
