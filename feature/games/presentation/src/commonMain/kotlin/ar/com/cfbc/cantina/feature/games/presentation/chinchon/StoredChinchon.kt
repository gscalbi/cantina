package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonHand
import ar.com.cfbc.cantina.feature.games.domain.ChinchonHandResult
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMeld
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPileMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.Deck
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Cómo queda el partido en el teléfono. Cada carta es su lugar en [Deck.FIFTY]. */
@Serializable
private data class StoredChinchon(
    val level: ChinchonLevel,
    val target: Int,
    val withJokers: Boolean,
    val scores: Map<ChinchonPlayer, Int>,
    val myCards: List<Int>,
    val players: List<ChinchonPlayer>,
    val cards: Map<ChinchonPlayer, List<Int>>,
    val stock: List<Int>,
    val pile: List<Int>,
    val reshuffleOrder: List<Int>? = null,
    val turn: ChinchonPlayer? = null,
    val takenFromPile: Int? = null,
    val pileMoves: List<StoredPileMove>,
    val result: StoredHandResult? = null,
)

@Serializable
private data class StoredPileMove(
    val player: ChinchonPlayer,
    val card: Int,
    val isTaken: Boolean,
)

@Serializable
private data class StoredHandResult(
    val cutter: ChinchonPlayer? = null,
    val melds: List<StoredMeld>,
    val loose: Map<ChinchonPlayer, List<Int>>,
    val points: Map<ChinchonPlayer, Int>,
)

@Serializable
private data class StoredMeld(
    val owner: ChinchonPlayer,
    val cards: List<Int>,
    val added: Map<Int, ChinchonPlayer>,
)

private val ChinchonJson = Json { ignoreUnknownKeys = true }

internal fun ChinchonMatch.encode(): String {
    val hand = game.hand
    return ChinchonJson.encodeToString(
        StoredChinchon(
            level = level,
            target = game.rules.target,
            withJokers = game.rules.withJokers,
            scores = game.scores,
            myCards = myCards.toIds(),
            players = hand.players,
            cards = hand.cards.mapValues { (_, cards) -> cards.toIds() },
            stock = hand.stock.toIds(),
            pile = hand.pile.toIds(),
            reshuffleOrder = hand.reshuffleOrder?.toIds(),
            turn = hand.turn,
            takenFromPile = hand.takenFromPile?.toId(),
            pileMoves = hand.pileMoves.map { StoredPileMove(it.player, it.card.toId(), it.isTaken) },
            result = hand.result?.toStored(),
        ),
    )
}

/** Un partido que ya no se puede leer se descarta: es mejor empezar otro que una app que no abre. */
internal fun String.decodeChinchonMatch(): ChinchonMatch? =
    try {
        ChinchonJson.decodeFromString<StoredChinchon>(this).toChinchonMatch()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun StoredChinchon.toChinchonMatch(): ChinchonMatch {
    val rules = ChinchonRules(scores.size, target, withJokers)
    require(ChinchonPlayer.entries.take(rules.playerCount).all { it in scores } && players.all { it in cards })
    require(myCards.toSet() == cards[Me].orEmpty().toSet())
    val hand =
        ChinchonHand(
            players = players,
            cards = cards.mapValues { (_, ids) -> ids.toCards() },
            stock = stock.toCards(),
            pile = pile.toCards(),
            reshuffleOrder = reshuffleOrder?.toCards(),
            turn = turn,
            takenFromPile = takenFromPile?.toCard(),
            pileMoves = pileMoves.map { ChinchonPileMove(it.player, it.card.toCard(), it.isTaken) },
            result = result?.toHandResult(),
        )
    return ChinchonMatch(level, ChinchonGame(rules, scores, hand), myCards.toCards())
}

private fun ChinchonHandResult.toStored() =
    StoredHandResult(
        cutter = cutter,
        melds = melds.map { StoredMeld(it.owner, it.cards.toIds(), it.added.mapKeys { (card) -> card.toId() }) },
        loose = loose.mapValues { (_, cards) -> cards.toIds() },
        points = points,
    )

private fun StoredHandResult.toHandResult() =
    ChinchonHandResult(
        cutter = cutter,
        melds =
            melds.map { meld ->
                val added = meld.added.mapKeys { (id) -> requireNotNull(id.toCard() as? Card.Numbered) }
                ChinchonMeld(meld.owner, meld.cards.toCards(), added)
            },
        loose = loose.mapValues { (_, ids) -> ids.toCards() },
        points = points,
    )

private fun Card.toId(): Int = Deck.FIFTY.cards.indexOf(this)

private fun Int.toCard(): Card = requireNotNull(Deck.FIFTY.cards.getOrNull(this))

private fun List<Card>.toIds(): List<Int> = map { it.toId() }

private fun List<Int>.toCards(): List<Card> = map { it.toCard() }
