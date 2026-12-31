package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonHandResult
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMeld
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.ChinchonView
import ar.com.cfbc.cantina.feature.games.domain.EnvidoBid
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorBid
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoBid
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoHandResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlay
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.domain.florScoreOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

@Serializable
internal data class MoveDto(
    val type: String,
    val card: String? = null,
)

@Serializable
internal data class PlayDto(
    val seat: Int,
    val card: String,
)

@Serializable
internal data class TrucoBidDto(
    val call: String,
    val seat: Int,
    val isAccepted: Boolean,
)

@Serializable
internal data class TantoBidDto(
    val calls: List<String>,
    val seat: Int,
)

@Serializable
internal data class TantoDto(
    val winner: Int,
    val points: Int,
    val manoScore: Int? = null,
    val pieScore: Int? = null,
)

@Serializable
internal data class TrucoHandResultDto(
    val winner: Int,
    val points: Int,
)

@Serializable
internal data class TrucoViewDto(
    val scores: List<Int>,
    val mano: Int,
    val turn: Int? = null,
    val cards: List<String>,
    val envidoScore: Int,
    val rivalCardCount: Int,
    val plays: List<PlayDto>,
    val trickWinners: List<Int?>,
    val truco: TrucoBidDto? = null,
    val envido: TantoBidDto? = null,
    val flor: TantoBidDto? = null,
    val tanto: TantoDto? = null,
    val tantoCards: List<String>,
    val handResult: TrucoHandResultDto? = null,
    val legalMoves: List<MoveDto>,
)

@Serializable
internal data class MeldDto(
    val seat: Int,
    val cards: List<String>,
    val added: List<PlayDto>,
)

@Serializable
internal data class ChinchonSeatResultDto(
    val seat: Int,
    val loose: List<String>,
    val points: Int,
)

@Serializable
internal data class ChinchonHandResultDto(
    val cutter: Int? = null,
    val melds: List<MeldDto>,
    val seats: List<ChinchonSeatResultDto>,
)

@Serializable
internal data class ChinchonViewDto(
    val scores: List<Int>,
    val hand: List<Int>,
    val turn: Int? = null,
    val cards: List<String>,
    val pileTop: String? = null,
    val handResult: ChinchonHandResultDto? = null,
    val legalMoves: List<MoveDto>,
)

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

@Serializable
internal data class BochasHandResultDto(
    val winner: Int? = null,
    val points: Int,
)

@Serializable
internal data class BochasViewDto(
    val scores: List<Int>,
    val starter: Int,
    val turn: Int? = null,
    val bochin: SpotDto? = null,
    val played: List<PlayedBochaDto>,
    val left: List<Int>,
    val result: BochasHandResultDto? = null,
)

internal fun TrucoViewDto.toTrucoView(
    table: TableDto,
    ring: SeatRing,
): TrucoView {
    fun player(seat: Int) = TrucoPlayer.entries[ring.fromMe(seat)]
    val myCards = cards.map { it.toNumberedCard() }
    val allPlays = plays.map { TrucoPlay(player(it.seat), it.card.toNumberedCard()) }
    val dealt = myCards + allPlays.filter { it.player == TrucoPlayer.ONE }.map { it.card }
    return TrucoView(
        rules = TrucoRules(table.target, table.withFlor),
        player = TrucoPlayer.ONE,
        scores = TrucoPlayer.entries.zip(ring.inOrder(scores)).toMap(),
        mano = player(mano),
        turn = turn?.let(::player),
        cards = myCards,
        envidoScore = envidoScore,
        florScore = if (table.withFlor) florScoreOf(dealt) else null,
        rivalCardCount = rivalCardCount,
        plays = allPlays,
        trickWinners = trickWinners.map { it?.let(::player) },
        truco = truco?.let { TrucoBid(enumOf<TrucoCall>(it.call), player(it.seat), it.isAccepted) },
        envido = envido?.let { bid -> EnvidoBid(bid.calls.map { enumOf<EnvidoCall>(it) }, player(bid.seat)) },
        flor = flor?.let { FlorBid(enumOf<FlorCall>(it.calls.last()), player(it.seat)) },
        tanto = tanto?.let { TantoResult(player(it.winner), it.points, it.manoScore, it.pieScore) },
        tantoCards = tantoCards.map { it.toNumberedCard() },
        handResult = handResult?.let { TrucoHandResult(player(it.winner), it.points) },
        winner = table.winner?.let(::player),
        legalMoves = legalMoves.map { it.toTrucoMove() },
    )
}

internal fun ChinchonViewDto.toChinchonView(
    table: TableDto,
    ring: SeatRing,
): ChinchonView {
    fun player(seat: Int) = ChinchonPlayer.entries[ring.fromMe(seat)]
    return ChinchonView(
        rules = ChinchonRules(table.players.size, table.target, table.withJokers),
        player = ChinchonPlayer.ONE,
        scores = ChinchonPlayer.entries.zip(ring.inOrder(scores)).toMap(),
        players = hand.map(::player),
        turn = turn?.let(::player),
        cards = cards.map { it.toCard() },
        pileTop = pileTop?.toCard(),
        handResult =
            handResult?.let { result ->
                ChinchonHandResult(
                    cutter = result.cutter?.let(::player),
                    melds =
                        result.melds.map { meld ->
                            ChinchonMeld(
                                owner = player(meld.seat),
                                cards = meld.cards.map { it.toCard() },
                                added = meld.added.associate { it.card.toNumberedCard() to player(it.seat) },
                            )
                        },
                    loose = result.seats.associate { seat -> player(seat.seat) to seat.loose.map { it.toCard() } },
                    points = result.seats.associate { player(it.seat) to it.points },
                )
            },
        winner = table.winner?.let(::player),
        legalMoves = legalMoves.map { it.toChinchonMove() },
    )
}

/** Los lugares van sin redondear: repetir el tiro siguiente tiene que terminar donde dijo el servidor. */
internal fun BochasViewDto.toBochasGame(
    table: TableDto,
    ring: SeatRing,
): BochasGame {
    require(table.players.size == BochasPlayer.entries.size) { "Not a bochas table: ${table.players.size} seats" }

    fun player(seat: Int) = BochasPlayer.entries[ring.fromMe(seat)]
    return BochasGame(
        rules = BochasRules(table.target),
        scores = BochasPlayer.entries.zip(ring.inOrder(scores)).toMap(),
        hand =
            BochasHand(
                starter = player(starter),
                bochin = bochin?.let { Spot(it.x, it.y) },
                played = played.map { PlayedBocha(player(it.seat), Spot(it.x, it.y)) },
                left = BochasPlayer.entries.zip(ring.inOrder(left)).toMap(),
                turn = turn?.let(::player),
                result = result?.let { BochasHandResult(it.winner?.let(::player), it.points) },
            ),
    )
}

private fun MoveDto.toTrucoMove(): TrucoMove =
    when (enumOf<MoveKind>(type)) {
        MoveKind.PLAY_CARD -> TrucoMove.PlayCard(card.orEmpty().toNumberedCard())
        MoveKind.TRUCO, MoveKind.RETRUCO, MoveKind.VALE_CUATRO -> TrucoMove.CallTruco(enumOf(type))
        MoveKind.ENVIDO, MoveKind.REAL_ENVIDO, MoveKind.FALTA_ENVIDO -> TrucoMove.CallEnvido(enumOf(type))
        MoveKind.FLOR, MoveKind.CONTRAFLOR, MoveKind.CONTRAFLOR_AL_RESTO -> TrucoMove.CallFlor(enumOf(type))
        MoveKind.ACCEPT -> TrucoMove.Accept
        MoveKind.DECLINE -> TrucoMove.Decline
        MoveKind.FOLD -> TrucoMove.Fold
        else -> throw SerializationException("Not a truco move: $type")
    }

private fun MoveDto.toChinchonMove(): ChinchonMove =
    when (enumOf<MoveKind>(type)) {
        MoveKind.DRAW_FROM_STOCK -> ChinchonMove.DrawFromStock
        MoveKind.DRAW_FROM_PILE -> ChinchonMove.DrawFromPile
        MoveKind.DISCARD -> ChinchonMove.Discard(card.orEmpty().toNumberedCard())
        MoveKind.CUT -> ChinchonMove.Cut(card.orEmpty().toNumberedCard())
        else -> throw SerializationException("Not a chinchon move: $type")
    }

internal fun TrucoMove.toMoveRequest(version: Long): MoveRequest =
    when (this) {
        is TrucoMove.PlayCard -> MoveRequest(version, MoveKind.PLAY_CARD.code, card.code)
        is TrucoMove.CallTruco -> MoveRequest(version, call.code, card = null)
        is TrucoMove.CallEnvido -> MoveRequest(version, call.code, card = null)
        is TrucoMove.CallFlor -> MoveRequest(version, call.code, card = null)
        TrucoMove.Accept -> MoveRequest(version, MoveKind.ACCEPT.code, card = null)
        TrucoMove.Decline -> MoveRequest(version, MoveKind.DECLINE.code, card = null)
        TrucoMove.Fold -> MoveRequest(version, MoveKind.FOLD.code, card = null)
    }

internal fun ChinchonMove.toMoveRequest(version: Long): MoveRequest =
    when (this) {
        ChinchonMove.DrawFromStock -> MoveRequest(version, MoveKind.DRAW_FROM_STOCK.code, card = null)
        ChinchonMove.DrawFromPile -> MoveRequest(version, MoveKind.DRAW_FROM_PILE.code, card = null)
        is ChinchonMove.Discard -> MoveRequest(version, MoveKind.DISCARD.code, card.code)
        is ChinchonMove.Cut -> MoveRequest(version, MoveKind.CUT.code, card.code)
    }

internal fun BochasMove.toMoveRequest(version: Long): MoveRequest =
    MoveRequest(version, kind.code, card = null, aim, power)
