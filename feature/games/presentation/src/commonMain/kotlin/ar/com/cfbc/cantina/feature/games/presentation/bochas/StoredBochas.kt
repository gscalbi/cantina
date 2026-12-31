package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Cómo queda el partido en el teléfono. */
@Serializable
private data class StoredBochas(
    val level: BochasLevel,
    val target: Int,
    val scores: Map<BochasPlayer, Int>,
    val starter: BochasPlayer,
    val bochin: StoredSpot? = null,
    val played: List<StoredBocha>,
    val left: Map<BochasPlayer, Int>,
    val turn: BochasPlayer? = null,
    val result: StoredResult? = null,
)

@Serializable
private data class StoredSpot(
    val x: Double,
    val y: Double,
)

@Serializable
private data class StoredBocha(
    val player: BochasPlayer,
    val spot: StoredSpot,
)

@Serializable
private data class StoredResult(
    val winner: BochasPlayer? = null,
    val points: Int,
)

private val BochasJson = Json { ignoreUnknownKeys = true }

internal fun BochasMatch.encode(): String {
    val hand = game.hand
    return BochasJson.encodeToString(
        StoredBochas(
            level = level,
            target = game.rules.target,
            scores = game.scores,
            starter = hand.starter,
            bochin = hand.bochin?.toStoredSpot(),
            played = hand.played.map { StoredBocha(it.player, it.spot.toStoredSpot()) },
            left = hand.left,
            turn = hand.turn,
            result = hand.result?.let { StoredResult(it.winner, it.points) },
        ),
    )
}

/** Un partido que ya no se puede leer se descarta: es mejor empezar otro que una app que no abre. */
internal fun String.decodeBochasMatch(): BochasMatch? =
    try {
        BochasJson.decodeFromString<StoredBochas>(this).toBochasMatch()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun StoredBochas.toBochasMatch(): BochasMatch {
    require(BochasPlayer.entries.all { it in scores && it in left })
    requirePlayable()
    val hand =
        BochasHand(
            starter = starter,
            bochin = bochin?.toSpot(),
            played = played.map { PlayedBocha(it.player, it.spot.toSpot()) },
            left = left,
            turn = turn,
            result = result?.let { BochasHandResult(it.winner, it.points) },
        )
    hand.requireFairResult()
    return BochasMatch(level, BochasGame(BochasRules(target), scores, hand))
}

/** Que haya ganado quien quedó más cerca, y por esos tantos. */
private fun BochasHand.requireFairResult() {
    val (winner, points) = result ?: return
    if (winner != null) require(winner == leader && left.values.all { it == 0 })
    require(points == scoring.size)
}

/** Con cuentas que no cierran, la mano podría no terminar nunca. */
private fun StoredBochas.requirePlayable() {
    require((turn == null) == (result != null))
    require(scores.values.all { it in 0..target } && left.values.all { it in 0..BochasHand.BOCHAS_EACH })
    require(left.all { (player, count) -> played.count { it.player == player } + count <= BochasHand.BOCHAS_EACH })
    if (bochin == null) require(turn == starter && left.values.all { it == BochasHand.BOCHAS_EACH })
    if (turn != null) require(left.getValue(turn) > 0 && scores.values.all { it < target })
    val spots = played.map { it.spot } + listOfNotNull(bochin)
    require(spots.all { it.x in 0.0..BochasCourt.WIDTH && it.y in 0.0..BochasCourt.LENGTH })
}

private fun Spot.toStoredSpot() = StoredSpot(x, y)

private fun StoredSpot.toSpot() = Spot(x, y)
