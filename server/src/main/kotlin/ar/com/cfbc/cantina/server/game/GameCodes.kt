package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Deck

/** Cómo se escribe un valor en la base y en la API: `REAL_ENVIDO` es `real_envido`. */
internal val Enum<*>.code: String get() = name.lowercase()

internal inline fun <reified T : Enum<T>> enumOf(code: String): T = checkNotNull(enumOrNull<T>(code))

internal inline fun <reified T : Enum<T>> enumOrNull(code: String): T? = enumValues<T>().find { it.code == code }

/** `7-coins` o `joker-1`. */
internal val Card.code: String
    get() =
        when (this) {
            is Card.Numbered -> "$number-${suit.name.lowercase()}"
            is Card.Joker -> "joker-$id"
        }

private val CardsByCode = Deck.FIFTY.cards.associateBy { it.code }

/** Vacío si no hay ninguna, como en las bochas. */
internal fun String.toCards(): List<Card> = if (isEmpty()) emptyList() else split(',').map(CardsByCode::getValue)

/** El comodín nunca se juega ni se tira. */
internal fun numberedCardOrNull(code: String): Card.Numbered? = CardsByCode[code] as? Card.Numbered
