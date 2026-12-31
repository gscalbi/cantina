package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import kotlinx.serialization.Serializable

/** Lo que el jugador puede hacer. [type] y [card] se mandan igual para jugar. */
@Serializable
internal data class MoveDto(
    val type: String,
    val card: String?,
)

@Serializable
internal data class PlayDto(
    val seat: Int,
    val card: String,
)

/** @property isAccepted `false` si falta que lo contesten. */
@Serializable
internal data class TrucoBidDto(
    val call: String,
    val seat: Int,
    val isAccepted: Boolean,
)

/** Los cantos, en orden, y quién hizo el último. En la flor es uno solo. */
@Serializable
internal data class TantoBidDto(
    val calls: List<String>,
    val seat: Int,
)

/** @property manoScore y [pieScore] son los tantos dichos en voz alta. */
@Serializable
internal data class TantoDto(
    val winner: Int,
    val points: Int,
    val manoScore: Int?,
    val pieScore: Int?,
)

@Serializable
internal data class TrucoHandResultDto(
    val winner: Int,
    val points: Int,
)

/**
 * Lo que ve un jugador de truco. Del rival, solo las cartas que jugó y, al terminar la mano, las del tanto que ganó.
 *
 * @property scores los puntos, por silla.
 * @property turn quién juega o contesta; `null` si terminó la mano o la partida.
 * @property trickWinners quién ganó cada baza completa; `null` si fue parda.
 */
@Serializable
internal data class TrucoViewDto(
    val scores: List<Int>,
    val mano: Int,
    val turn: Int?,
    val cards: List<String>,
    val envidoScore: Int,
    val rivalCardCount: Int,
    val plays: List<PlayDto>,
    val trickWinners: List<Int?>,
    val truco: TrucoBidDto?,
    val envido: TantoBidDto?,
    val flor: TantoBidDto?,
    val tanto: TantoDto?,
    val tantoCards: List<String>,
    val handResult: TrucoHandResultDto?,
    val legalMoves: List<MoveDto>,
)

/** @property added las cartas que sumaron los demás y quién puso cada una. */
@Serializable
internal data class MeldDto(
    val seat: Int,
    val cards: List<String>,
    val added: List<PlayDto>,
)

/** @property loose lo que le quedó suelto y [points] lo que anota. */
@Serializable
internal data class ChinchonSeatResultDto(
    val seat: Int,
    val loose: List<String>,
    val points: Int,
)

/** @property cutter `null` si la mano se cerró porque se terminó el mazo. */
@Serializable
internal data class ChinchonHandResultDto(
    val cutter: Int?,
    val melds: List<MeldDto>,
    val seats: List<ChinchonSeatResultDto>,
)

/**
 * Lo que ve un jugador de chinchón. Las cartas de los demás aparecen solo en [handResult].
 *
 * @property scores los puntos, por silla, también de los que quedaron afuera.
 * @property hand las sillas que juegan esta mano, en orden: la primera es la mano y la última reparte.
 * @property turn quién juega; `null` si terminó la mano o la partida.
 * @property cards con la recién robada al final.
 * @property pileTop `null` si alguien acaba de tomar la única.
 */
@Serializable
internal data class ChinchonViewDto(
    val scores: List<Int>,
    val hand: List<Int>,
    val turn: Int?,
    val cards: List<String>,
    val pileTop: String?,
    val handResult: ChinchonHandResultDto?,
    val legalMoves: List<MoveDto>,
)

/** Un lugar de la cancha, en metros. Va con todos los decimales: desde ahí la app repite el tiro siguiente. */
@Serializable
internal data class SpotDto(
    val x: Double,
    val y: Double,
)

@Serializable
internal data class PlayedBochaDto(
    val seat: Int,
    val x: Double,
    val y: Double,
)

/** @property winner `null` si la mano se anuló. */
@Serializable
internal data class BochasHandResultDto(
    val winner: Int?,
    val points: Int,
)

/**
 * El partido de bochas. No hay nada oculto: los dos ven lo mismo.
 *
 * @property scores los tantos, por silla.
 * @property starter quien tira el bochín y la primera bocha de la mano.
 * @property turn quién tira; `null` si terminó la mano o el partido.
 * @property bochin `null` si todavía no se tiró.
 * @property played las que siguen en la cancha, en el orden en que se tiraron.
 * @property left cuántas bochas le quedan a cada silla.
 */
@Serializable
internal data class BochasViewDto(
    val scores: List<Int>,
    val starter: Int,
    val turn: Int?,
    val bochin: SpotDto?,
    val played: List<PlayedBochaDto>,
    val left: List<Int>,
    val result: BochasHandResultDto?,
)

internal fun TrucoMatch.toTrucoViewDto(seat: Int): TrucoViewDto {
    val view = game.viewFor(TrucoPlayer.entries[seat])
    return TrucoViewDto(
        scores = TrucoPlayer.entries.map(view.scores::getValue),
        mano = view.mano.ordinal,
        turn = turn,
        cards = view.cards.map { it.code },
        envidoScore = view.envidoScore,
        rivalCardCount = view.rivalCardCount,
        plays = view.plays.map { PlayDto(it.player.ordinal, it.card.code) },
        trickWinners = view.trickWinners.map { it?.ordinal },
        truco = view.truco?.let { TrucoBidDto(it.call.code, it.by.ordinal, it.accepted) },
        envido = view.envido?.let { bid -> TantoBidDto(bid.calls.map { it.code }, bid.by.ordinal) },
        flor = view.flor?.let { TantoBidDto(listOf(it.call.code), it.by.ordinal) },
        tanto = view.tanto?.let { TantoDto(it.winner.ordinal, it.points, it.manoScore, it.pieScore) },
        tantoCards = view.tantoCards.map { it.code },
        handResult = view.handResult?.let { TrucoHandResultDto(it.winner.ordinal, it.points) },
        legalMoves = if (turn == seat) view.legalMoves.map { it.toGameMove().toMoveDto() } else emptyList(),
    )
}

internal fun ChinchonMatch.toChinchonViewDto(seat: Int): ChinchonViewDto {
    val view = game.viewFor(ChinchonPlayer.entries[seat])
    return ChinchonViewDto(
        scores =
            view.scores.entries
                .sortedBy { it.key }
                .map { it.value },
        hand = view.players.map { it.ordinal },
        turn = view.turn?.ordinal,
        cards = view.cards.map { it.code },
        pileTop = view.pileTop?.code,
        handResult =
            view.handResult?.let { result ->
                ChinchonHandResultDto(
                    cutter = result.cutter?.ordinal,
                    melds =
                        result.melds.map { meld ->
                            val added = meld.added.map { (card, player) -> PlayDto(player.ordinal, card.code) }
                            MeldDto(meld.owner.ordinal, meld.cards.map { it.code }, added)
                        },
                    seats =
                        result.points.map { (player, points) ->
                            ChinchonSeatResultDto(
                                player.ordinal,
                                result.loose.getValue(player).map { it.code },
                                points,
                            )
                        },
                )
            },
        legalMoves = view.legalMoves.map { it.toGameMove().toMoveDto() },
    )
}

internal fun BochasMatch.toBochasViewDto(): BochasViewDto {
    val hand = game.hand
    return BochasViewDto(
        scores = BochasPlayer.entries.map(game.scores::getValue),
        starter = hand.starter.ordinal,
        turn = turn,
        bochin = hand.bochin?.let { SpotDto(it.x, it.y) },
        played = hand.played.map { PlayedBochaDto(it.player.ordinal, it.spot.x, it.spot.y) },
        left = BochasPlayer.entries.map(hand.left::getValue),
        result = hand.result?.let { BochasHandResultDto(it.winner?.ordinal, it.points) },
    )
}

private fun GameMove.toMoveDto() = MoveDto(kind.code, card?.code)
