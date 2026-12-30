package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Deck
import kotlinx.serialization.SerializationException

/** Cómo escribe un valor el servidor: `REAL_ENVIDO` es `real_envido`. */
internal val Enum<*>.code: String get() = name.lowercase()

internal inline fun <reified T : Enum<T>> enumOrNull(code: String): T? = enumValues<T>().find { it.code == code }

/** Un valor que esta versión no conoce es una respuesta que no se puede leer. */
internal inline fun <reified T : Enum<T>> enumOf(code: String): T =
    enumOrNull<T>(code) ?: throw SerializationException("Unknown value: $code")

/** `7-coins` o `joker-1`. */
internal val Card.code: String
    get() =
        when (this) {
            is Card.Numbered -> "$number-${suit.code}"
            is Card.Joker -> "joker-$id"
        }

private val CardsByCode = Deck.FIFTY.cards.associateBy { it.code }

internal fun String.toCard(): Card = CardsByCode[this] ?: throw SerializationException("Unknown card: $this")

internal fun String.toNumberedCard(): Card.Numbered =
    toCard() as? Card.Numbered ?: throw SerializationException("Not a numbered card: $this")
