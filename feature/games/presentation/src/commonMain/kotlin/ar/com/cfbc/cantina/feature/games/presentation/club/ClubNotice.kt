package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_me
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_me_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_rival_my_turn
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_rival_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_game_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_reconnecting_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_reconnecting_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_keep_playing
import org.jetbrains.compose.resources.StringResource

/** Lo que tapa los botones de una partida entre gente. Sin [button] se va solo. */
internal data class ClubNotice(
    val title: UiText,
    val text: UiText,
    val button: StringResource?,
    val isAboutMe: Boolean = false,
)

/** Mientras no hay conexión no se puede jugar. */
internal fun TableConnection.toNotice(): ClubNotice? =
    when (this) {
        TableConnection.CONNECTED -> {
            null
        }

        TableConnection.RECONNECTING -> {
            ClubNotice(
                title = UiText.Resource(Res.string.club_reconnecting_title),
                text = UiText.Resource(Res.string.club_reconnecting_text),
                button = null,
            )
        }

        TableConnection.LOST -> {
            ClubNotice(
                title = UiText.Resource(Res.string.club_offline_title),
                text = UiText.Resource(Res.string.club_offline_game_text),
                button = Res.string.club_retry,
            )
        }
    }

/**
 * Si se venció el tiempo de alguien. [isMyTurn]: ahora juega quien usa la app. [hasMissedTurn]: le tocaba y la mesa
 * siguió sin su jugada; la última puede ser ya la del rival.
 */
internal fun ClubTable.machineNotice(
    isMyTurn: Boolean,
    hasMissedTurn: Boolean,
): ClubNotice? {
    val seat = if (hasMissedTurn) 0 else lastMove?.takeIf { it.byMachine }?.seat ?: return null
    val isMine = seat == 0
    return ClubNotice(
        title =
            if (isMine) {
                UiText.Resource(Res.string.club_machine_for_me)
            } else {
                UiText.Resource(Res.string.club_machine_for_rival, listOf(seats[seat].name.orSomeone()))
            },
        text =
            UiText.Resource(
                when {
                    isMine -> Res.string.club_machine_for_me_text
                    isMyTurn -> Res.string.club_machine_for_rival_my_turn
                    else -> Res.string.club_machine_for_rival_text
                },
            ),
        button = Res.string.sudoku_keep_playing,
        isAboutMe = isMine,
    )
}
