package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_chinchon_no_jokers
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_limit
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_missing
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_missing_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_inside
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_rival_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_room_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_someone
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_closed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_target
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_target_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_target_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_target_no_jokers
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_truco_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_truco_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title

/** El nombre de pila de alguien que quizás no se sabe. */
internal fun String?.orSomeone(): UiText =
    if (this == null) UiText.Resource(Res.string.club_someone) else UiText.DynamicString(this)

/** Quien juega en contra. [isOnly]: es el único. */
internal fun TableSeat.toRivalUi(isOnly: Boolean): RivalUi =
    if (name == null && isOnly) {
        RivalUi(
            name = UiText.Resource(Res.string.club_rival),
            nameInside = UiText.Resource(Res.string.club_rival_inside),
            shortName = UiText.Resource(Res.string.club_rival_short),
        )
    } else {
        RivalUi(name.orSomeone())
    }

internal fun TableSettings.title(): UiText =
    UiText.Resource(
        when (game) {
            ClubGame.TRUCO -> Res.string.truco_title
            ClubGame.CHINCHON -> Res.string.club_chinchon
            ClubGame.BOCHAS -> Res.string.games_bochas
        },
        listOf(target),
    )

/** «A 30, sin flor». */
internal fun TableSettings.rules(): UiText =
    UiText.Resource(
        when (game) {
            ClubGame.TRUCO -> if (withFlor) Res.string.club_target_flor else Res.string.club_target_no_flor
            ClubGame.CHINCHON -> if (withJokers) Res.string.club_target else Res.string.club_target_no_jokers
            ClubGame.BOCHAS -> Res.string.club_target
        },
        listOf(target),
    )

/** «Truco a 30, sin flor» o «Chinchón a 100 · falta 1 de 3». */
internal fun OpenTable.description(): UiText {
    val missing = settings.seatCount - seatedCount
    return when (settings.game) {
        ClubGame.TRUCO -> {
            val name = if (settings.withFlor) Res.string.club_truco_flor else Res.string.club_truco_no_flor
            UiText.Resource(name, listOf(settings.target))
        }

        ClubGame.CHINCHON -> {
            val name = if (settings.withJokers) Res.string.club_chinchon else Res.string.club_chinchon_no_jokers
            UiText.Resource(
                if (missing == 1) Res.string.club_missing else Res.string.club_missing_many,
                listOf(UiText.Resource(name, listOf(settings.target)), missing, settings.seatCount),
            )
        }

        ClubGame.BOCHAS -> {
            UiText.Resource(Res.string.games_bochas)
        }
    }
}

/** Por qué no se pudo abrir una mesa o sentarse en una. */
internal fun TableError.toUiText(): UiText =
    when (this) {
        is TableError.Network -> {
            error.toUiText()
        }

        is TableError.Refused -> {
            when (problem) {
                TableProblem.TABLE_FULL -> UiText.Resource(Res.string.club_table_full)
                TableProblem.NOT_FOUND -> UiText.Resource(Res.string.club_table_closed)
                TableProblem.LIMIT_REACHED -> UiText.Resource(Res.string.club_limit)
                TableProblem.ROOM_FULL -> UiText.Resource(Res.string.club_room_full)
                else -> DataError.Network.CONFLICT.toUiText()
            }
        }
    }

/** Se sentó o ya estaba en otra: en los dos casos hay una mesa para mostrar. */
internal val EmptyResult<TableError>.hasTable: Boolean
    get() =
        when (this) {
            is Result.Success -> true
            is Result.Failure -> (error as? TableError.Refused)?.problem == TableProblem.ALREADY_SEATED
        }
