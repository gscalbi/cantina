package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.EnvidoBid
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorBid
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoBid
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoHand
import ar.com.cfbc.cantina.feature.games.domain.TrucoHandResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlay
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Cómo queda el partido en el teléfono. */
@Serializable
private data class StoredTruco(
    val level: TrucoLevel,
    val target: Int,
    val withFlor: Boolean,
    val scores: Map<TrucoPlayer, Int>,
    val mano: TrucoPlayer,
    val dealt: Map<TrucoPlayer, List<StoredCard>>,
    val plays: List<StoredPlay>,
    val truco: StoredTrucoBid? = null,
    val envido: StoredEnvidoBid? = null,
    val flor: StoredFlorBid? = null,
    val tanto: StoredTanto? = null,
    val result: StoredResult? = null,
    val isTantoSeen: Boolean = false,
)

@Serializable
private data class StoredCard(
    val number: Int,
    val suit: Suit,
)

@Serializable
private data class StoredPlay(
    val player: TrucoPlayer,
    val card: StoredCard,
)

@Serializable
private data class StoredTrucoBid(
    val call: TrucoCall,
    val by: TrucoPlayer,
    val accepted: Boolean,
)

@Serializable
private data class StoredEnvidoBid(
    val calls: List<EnvidoCall>,
    val by: TrucoPlayer,
)

@Serializable
private data class StoredFlorBid(
    val call: FlorCall,
    val by: TrucoPlayer,
)

@Serializable
private data class StoredTanto(
    val winner: TrucoPlayer,
    val points: Int,
    val manoScore: Int? = null,
    val pieScore: Int? = null,
)

@Serializable
private data class StoredResult(
    val winner: TrucoPlayer,
    val points: Int,
)

private val TrucoJson = Json { ignoreUnknownKeys = true }

internal fun TrucoMatch.encode(): String {
    val hand = game.hand
    return TrucoJson.encodeToString(
        StoredTruco(
            level = level,
            target = game.rules.target,
            withFlor = game.rules.withFlor,
            scores = game.scores,
            mano = hand.mano,
            dealt = hand.dealt.mapValues { (_, cards) -> cards.map { it.toStoredCard() } },
            plays = hand.plays.map { StoredPlay(it.player, it.card.toStoredCard()) },
            truco = hand.truco?.let { StoredTrucoBid(it.call, it.by, it.accepted) },
            envido = hand.envido?.let { StoredEnvidoBid(it.calls, it.by) },
            flor = hand.flor?.let { StoredFlorBid(it.call, it.by) },
            tanto = hand.tanto?.let { StoredTanto(it.winner, it.points, it.manoScore, it.pieScore) },
            result = hand.result?.let { StoredResult(it.winner, it.points) },
            isTantoSeen = isTantoSeen,
        ),
    )
}

/** Un partido que ya no se puede leer se descarta: es mejor empezar otro que una app que no abre. */
internal fun String.decodeTrucoMatch(): TrucoMatch? =
    try {
        TrucoJson.decodeFromString<StoredTruco>(this).toTrucoMatch()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun StoredTruco.toTrucoMatch(): TrucoMatch {
    require(TrucoPlayer.entries.all { it in scores && it in dealt })
    val hand =
        TrucoHand(
            mano = mano,
            dealt = dealt.mapValues { (_, cards) -> cards.map { it.toCard() } },
            plays = plays.map { TrucoPlay(it.player, it.card.toCard()) },
            truco = truco?.let { TrucoBid(it.call, it.by, it.accepted) },
            envido = envido?.let { EnvidoBid(it.calls, it.by) },
            flor = flor?.let { FlorBid(it.call, it.by) },
            tanto = tanto?.let { TantoResult(it.winner, it.points, it.manoScore, it.pieScore) },
            result = result?.let { TrucoHandResult(it.winner, it.points) },
        )
    return TrucoMatch(level, TrucoGame(TrucoRules(target, withFlor), scores, hand), isTantoSeen)
}

private fun Card.Numbered.toStoredCard() = StoredCard(number, suit)

private fun StoredCard.toCard() = Card.Numbered(number, suit)
