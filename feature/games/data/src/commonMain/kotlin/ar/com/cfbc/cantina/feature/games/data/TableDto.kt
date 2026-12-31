package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@Serializable
internal data class CreateTableRequest(
    val game: String,
    val target: Int,
    val seats: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val withCode: Boolean,
)

@Serializable
internal data class SitWithCodeRequest(
    val code: String,
)

@Serializable
internal data class NextHandRequest(
    val version: Long,
)

@Serializable
internal data class MoveRequest(
    val version: Long,
    val type: String,
    val card: String?,
    val aim: Int? = null,
    val power: Int? = null,
)

@Serializable
internal data class OpenTableDto(
    val id: Long,
    val game: String,
    val target: Int,
    val seats: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val openerName: String? = null,
    val seated: Int,
)

/** Las sillas se cuentan desde la de quien abrió la mesa. [mySeat] es la de quien usa la app. */
@Serializable
internal data class TableDto(
    val id: Long,
    val version: Long,
    val game: String,
    val target: Int,
    val seats: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val code: String? = null,
    val status: String,
    val mySeat: Int,
    val players: List<PlayerDto>,
    val secondsLeft: Long? = null,
    val isReady: Boolean,
    val lastMove: LastMoveDto? = null,
    val winner: Int? = null,
    val truco: TrucoViewDto? = null,
    val chinchon: ChinchonViewDto? = null,
    val bochas: BochasViewDto? = null,
)

@Serializable
internal data class PlayerDto(
    val name: String? = null,
    val status: String,
)

@Serializable
internal data class LastMoveDto(
    val seat: Int,
    val type: String,
    val byMachine: Boolean,
    val aim: Int? = null,
    val power: Int? = null,
)

@Serializable
internal data class TableProblemDto(
    val problem: String,
    /** Se lee aparte: aunque no se entienda, el motivo se conoce. */
    val table: JsonElement? = null,
)

internal fun TableSettings.toCreateTableRequest(withCode: Boolean) =
    CreateTableRequest(
        game = game.code,
        target = target,
        seats = seatCount,
        withFlor = withFlor,
        withJokers = withJokers,
        withCode = withCode,
    )

/** `null` si es de un juego que esta versión no conoce: las demás se muestran igual. */
internal fun OpenTableDto.toOpenTableOrNull(): OpenTable? =
    enumOrNull<ClubGame>(game)?.let { game ->
        OpenTable(
            id = id,
            settings = TableSettings(game, target, seats, withFlor, withJokers),
            openerName = openerName,
            seatedCount = seated,
        )
    }

/** [timeSource] mide lo que falta desde que llegó la respuesta: la hora del teléfono puede no ser la del servidor. */
internal fun TableDto.toClubTable(timeSource: TimeSource): ClubTable {
    val ring = SeatRing(mySeat, players.size)
    val settings = TableSettings(enumOf(game), target, seats, withFlor, withJokers)
    val status = enumOf<TableStatus>(status)
    if (settings.game == ClubGame.BOCHAS && status != TableStatus.WAITING) {
        requireNotNull(bochas) { "A started match without its view" }
    }
    return ClubTable(
        id = id,
        version = version,
        settings = settings,
        code = code,
        status = status,
        seats = ring.inOrder(players).map { TableSeat(it.name, enumOf(it.status)) },
        isOpener = mySeat == 0,
        turnEndsAt = secondsLeft?.let { timeSource.markNow() + it.seconds },
        isReady = isReady,
        lastMove = lastMove?.toLastMove(ring),
        winner = winner?.let(ring::fromMe),
        truco = truco?.toTrucoView(this, ring),
        chinchon = chinchon?.toChinchonView(this, ring),
        bochas = bochas?.toBochasGame(this, ring),
    )
}

private fun LastMoveDto.toLastMove(ring: SeatRing) =
    LastMove(
        seat = ring.fromMe(seat),
        kind = enumOf(type),
        byMachine = byMachine,
        bochasMove = enumOrNull<BochasThrow>(type)?.let(::toBochasMove),
    )

private fun LastMoveDto.toBochasMove(kind: BochasThrow): BochasMove {
    val move = BochasMove(kind, requireNotNull(aim), requireNotNull(power))
    require(move.isInRange) { "Impossible throw: $move" }
    return move
}

/** `null` si es un motivo que esta versión no conoce. */
internal fun TableProblemDto.toTableProblem(): TableProblem? = enumOrNull<TableProblem>(problem)

/** Las sillas contadas desde la de quien usa la app. Con una que no existe, la respuesta no se puede leer. */
internal class SeatRing(
    private val mySeat: Int,
    private val count: Int,
) {
    init {
        require(mySeat in 0 until count) { "Unknown seat: $mySeat" }
    }

    fun fromMe(seat: Int): Int {
        require(seat in 0 until count) { "Unknown seat: $seat" }
        return (seat - mySeat + count) % count
    }

    fun <T> inOrder(bySeat: List<T>): List<T> {
        require(bySeat.size == count) { "Not one for each seat: $bySeat" }
        return bySeat.drop(mySeat) + bySeat.take(mySeat)
    }
}
