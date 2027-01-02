package ar.com.cfbc.cantina.feature.menu.presentation.product

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_extra
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class OptionGroupUiTest {
    private val price = Money(1_000_000)
    private val size =
        OptionGroup(
            id = "tamano",
            name = "Tamaño",
            options =
                listOf(
                    ProductOption("entera", "Entera", Money(600_000)),
                    ProductOption("media", "Media", Money.Zero),
                ),
            setsPrice = true,
        )

    @Test
    fun aGroupThatSetsThePriceShowsTheFullPriceOfEveryOption() {
        val options = size.toOptionGroupUi(price, selectedOptionId = "media").options

        assertThat(options.map { it.price }).isEqualTo(
            listOf(UiText.DynamicString(Money(1_600_000).format()), UiText.DynamicString(price.format())),
        )
        assertThat(options.map { it.isSelected }).isEqualTo(listOf(false, true))
    }

    @Test
    fun aCommonExtraKeepsThePlusAndAFreeOptionShowsNothing() {
        val (paid, free) = size.copy(setsPrice = false).toOptionGroupUi(price, selectedOptionId = null).options

        val extra = paid.price as UiText.Resource
        assertThat(extra.id).isEqualTo(Res.string.product_extra)
        assertThat(extra.args).isEqualTo(listOf(Money(600_000).format()))
        assertThat(free.price).isNull()
    }
}
