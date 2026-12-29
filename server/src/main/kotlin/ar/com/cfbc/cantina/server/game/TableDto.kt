package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * @property game `truco` o `chinchon`.
 * @property target 15 o 30 en el truco; 50 o 100 en el chinchón.
 * @property seats cuántos juegan: 2 en el truco y de 2 a 4 en el chinchón.
 * @property withCode si solo entra quien tiene el código. Si no, la ve cualquiera.
 */
@Serializable
internal data class CreateTableRequest(
    val game: String,
    val target: Int,
    val seats: Int = 2,
    val withFlor: Boolean = false,
    val withJokers: Boolean = true,
    val withCode: Boolean = false,
)

@Serializable
internal data class SitWithCodeRequest(
    val code: String,
)

/** @property version la de la mesa que se estaba viendo. */
@Serializable
internal data class NextHandRequest(
    val version: Long,
)

/**
 * @property version la de la mesa que se estaba viendo.
 * @property type el [MoveKind], en minúsculas.
 * @property card por ejemplo `7-coins`, si la jugada es con una carta.
 */
@Serializable
internal data class MoveRequest(
    val version: Long,
    val type: String,
    val card: String? = null,
)

/** @property openerName nombre de pila de quien la abrió; `null` si no se sabe cuál es. */
@Serializable
internal data class OpenTableDto(
    val id: Long,
    val game: String,
    val target: Int,
    val seats: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val openerName: String?,
    val seated: Int,
)

/**
 * Una mesa como la ve quien está en la silla [mySeat]. Las sillas se cuentan desde 0, en el orden en que se sentaron.
 *
 * @property version cambia con cada novedad. Se manda con cada jugada y al esperar novedades.
 * @property code para compartir; `null` si la mesa es abierta.
 * @property status `waiting`, `playing` o `finished`.
 * @property secondsLeft lo que falta para que juegue la máquina o, terminada una mano, para que se reparta otra.
 * @property isReady si ya avisé que miré la mano que terminó.
 * @property lastMove lo que cambió la mesa a esta versión, si fue una jugada o alguien quedó afuera; si no, `null`.
 */
@Serializable
internal data class TableDto(
    val id: Long,
    val version: Long,
    val game: String,
    val target: Int,
    val seats: Int,
    val withFlor: Boolean,
    val withJokers: Boolean,
    val code: String?,
    val status: String,
    val mySeat: Int,
    val players: List<PlayerDto>,
    val secondsLeft: Long?,
    val isReady: Boolean,
    val lastMove: LastMoveDto?,
    val winner: Int?,
    val truco: TrucoViewDto?,
    val chinchon: ChinchonViewDto?,
)

/**
 * @property name nombre de pila; `null` si no se sabe cuál es o si eliminó la cuenta.
 * @property status `playing`, `eliminated`, `withdrawn` o `timed_out`.
 */
@Serializable
internal data class PlayerDto(
    val name: String?,
    val status: String,
)

/**
 * No trae la carta: la de cortar va tapada y las demás se ven en la mesa.
 *
 * @property type el [MoveKind], `withdrawn` o `timed_out`, en minúsculas.
 * @property byMachine si jugó la máquina porque se venció el tiempo.
 */
@Serializable
internal data class LastMoveDto(
    val seat: Int,
    val type: String,
    val byMachine: Boolean,
)

/**
 * @property problem el [TableProblem], en minúsculas.
 * @property table cómo está la mesa de quien lo pidió, si está en una.
 */
@Serializable
internal data class TableProblemDto(
    val problem: String,
    val table: TableDto? = null,
)

/** `null` si no es una mesa que se pueda armar. */
internal fun CreateTableRequest.toTableSettings(): TableSettings? {
    val kind = enumOrNull<GameKind>(game) ?: return null
    val (targets, seatCounts) =
        when (kind) {
            GameKind.TRUCO -> listOf(TrucoRules.SHORT, TrucoRules.LONG) to 2..2
            GameKind.CHINCHON -> listOf(ChinchonRules.SHORT, ChinchonRules.LONG) to 2..ChinchonPlayer.entries.size
        }
    return TableSettings(
        game = kind,
        target = target,
        withFlor = kind == GameKind.TRUCO && withFlor,
        withJokers = kind == GameKind.CHINCHON && withJokers,
        seatCount = seats,
    ).takeIf { target in targets && seats in seatCounts }
}

/** `null` si ese tipo o esa carta no existen. */
internal fun MoveRequest.toGameMove(): GameMove? {
    val kind = enumOrNull<MoveKind>(type)
    val parsedCard = card?.let(::numberedCardOrNull)
    return if (kind == null || (card != null && parsedCard == null)) null else GameMove(kind, parsedCard)
}

internal fun OpenTable.toOpenTableDto() =
    OpenTableDto(
        id = id,
        game = settings.game.code,
        target = settings.target,
        seats = settings.seatCount,
        withFlor = settings.withFlor,
        withJokers = settings.withJokers,
        openerName = openerName,
        seated = seatedCount,
    )

internal fun GameTable.toTableDto(
    seat: Int,
    clock: Clock,
) = TableDto(
    id = id,
    version = version,
    game = settings.game.code,
    target = settings.target,
    seats = settings.seatCount,
    withFlor = settings.withFlor,
    withJokers = settings.withJokers,
    code = code,
    status = status.code,
    mySeat = seat,
    players = seats.map { PlayerDto(it.name, it.status.code) },
    secondsLeft = turnDeadline?.let { (it - clock.now()).coerceAtLeast(0.seconds).inWholeSeconds },
    isReady = seats[seat].isReady,
    lastMove = lastEvent?.toLastMoveDto(),
    winner = match?.winner,
    truco = (match as? TrucoMatch)?.toTrucoViewDto(seat),
    chinchon = (match as? ChinchonMatch)?.toChinchonViewDto(seat),
)

private fun GameEvent.toLastMoveDto(): LastMoveDto? =
    when (this) {
        is GameEvent.Deal -> null
        is GameEvent.Move -> LastMoveDto(seat, move.kind.code, byMachine)
        is GameEvent.Withdrawal -> LastMoveDto(seat, reason.code, byMachine = false)
    }
