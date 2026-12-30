package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_hints
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_offline
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_other_account
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_refused
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_signed_out
import org.jetbrains.compose.resources.StringResource

/** Qué pasa con la partida en las tablas de los mejores. */
sealed interface SudokuTally {
    /** No suma, y por qué. */
    data class NotCounting(
        val reason: StringResource,
    ) : SudokuTally

    /** Jugando. [formattedBest] es `null` si todavía no tiene un tiempo en el nivel. */
    data class Counting(
        val formattedBest: String?,
        val monthPoints: Int,
    ) : SudokuTally

    /** Resuelta y sin respuesta del servidor. Con [isWaiting] no hay conexión y se vuelve a mandar sola. */
    data class Sending(
        val isWaiting: Boolean,
    ) : SudokuTally

    data class Counted(
        val points: Int,
        val monthPoints: Int,
        val isRecord: Boolean,
    ) : SudokuTally
}

internal fun SudokuGame.toTally(
    userId: Long?,
    isWaiting: Boolean,
): SudokuTally {
    val entry = entry
    val result = entry?.result
    return when {
        userId == null -> SudokuTally.NotCounting(Res.string.tally_signed_out)
        entry?.userId != userId -> SudokuTally.NotCounting(Res.string.tally_other_account)
        entry.gameId == null -> SudokuTally.NotCounting(Res.string.tally_offline)
        !isSolved -> SudokuTally.Counting(entry.bestSeconds?.formatElapsed(), entry.monthPoints)
        hasUsedHints -> SudokuTally.NotCounting(Res.string.tally_hints)
        result == null -> SudokuTally.Sending(isWaiting)
        result.points == 0 -> SudokuTally.NotCounting(Res.string.tally_refused)
        else -> SudokuTally.Counted(result.points, entry.monthPoints, result.isRecord)
    }
}
