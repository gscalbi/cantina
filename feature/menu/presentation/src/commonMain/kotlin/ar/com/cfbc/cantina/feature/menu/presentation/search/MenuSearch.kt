package ar.com.cfbc.cantina.feature.menu.presentation.search

import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.Product

private const val ACCENTED = "áàéèíìóòúùüñç"
private const val PLAIN = "aaeeiioouuunc"
private val RepeatedLetter = Regex("([a-z])\\1+")
private val NotInWords = Regex("[^a-z0-9]+")

/** Los productos con todas las palabras de [query] en el nombre o la descripción, en cualquier orden. */
internal fun Menu.search(query: String): List<Product> {
    val words = query.searchable().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return categories.flatMap { it.products }.filter { product ->
        val text = "${product.name} ${product.description}".searchable()
        words.all { it in text }
    }
}

/** Sin tildes, mayúsculas ni signos, y con las letras dobles como una sola: «muza» encuentra «Muzzarella». */
private fun String.searchable(): String =
    lowercase()
        .map { letter -> ACCENTED.indexOf(letter).let { if (it < 0) letter else PLAIN[it] } }
        .joinToString("")
        .replace(RepeatedLetter, "$1")
        .replace(NotInWords, " ")
