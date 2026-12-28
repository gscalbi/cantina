package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_expert
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_normal
import org.jetbrains.compose.resources.StringResource

private object GamesTextSpec {
    const val SECONDS_PER_MINUTE = 60
}

internal val SudokuLevel.label: StringResource
    get() =
        when (this) {
            SudokuLevel.EASY -> Res.string.setup_easy
            SudokuLevel.NORMAL -> Res.string.setup_normal
            SudokuLevel.HARD -> Res.string.setup_hard
            SudokuLevel.EXPERT -> Res.string.setup_expert
        }

/** Los segundos jugados, como `08:42`. */
internal fun Int.formatElapsed(): String =
    listOf(this / GamesTextSpec.SECONDS_PER_MINUTE, this % GamesTextSpec.SECONDS_PER_MINUTE)
        .joinToString(":") { it.toString().padStart(2, '0') }
