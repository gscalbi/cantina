package ar.com.cfbc.cantina.feature.menu.presentation.search

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.Category
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.presentation.Agua
import ar.com.cfbc.cantina.feature.menu.presentation.Milanesa
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test

class MenuSearchTest {
    private val pizza = Agua.copy(id = "pizza", name = "Pizza de muzzarella", description = "Con aceitunas.")
    private val gnocchi = Agua.copy(id = "noquis", name = "Ñoquis", description = "Con salsa y jamón crudo.")
    private val menu =
        Menu(
            isOpen = true,
            deliveryFee = Money.Zero,
            categories = listOf(Category("todo", "Todo", listOf(Milanesa, pizza, gnocchi))),
        )

    private fun idsOf(query: String) = menu.search(query).map { it.id }

    @Test
    fun accentsCaseAndDoubleLettersDoNotMatter() {
        listOf("muzarela", "MUZZA DE", "muzzarela").forEach { assertThat(idsOf(it)).containsExactly("pizza") }
        listOf("ñoquis", "NOQUIS", "jamon crudo", "JAMÓN CRUDO").forEach {
            assertThat(idsOf(it)).containsExactly("noquis")
        }
    }

    @Test
    fun everyWordHasToBeThereInAnyOrder() {
        // El teclado del iPhone cierra con punto y espacio.
        assertThat(idsOf("aceitunas pizza. ")).containsExactly("pizza")
        assertThat(idsOf("pizza crudo")).isEmpty()
    }

    @Test
    fun withoutLettersNothingIsFound() {
        listOf("", "  ", "¿?").forEach { assertThat(idsOf(it)).isEmpty() }
    }
}
