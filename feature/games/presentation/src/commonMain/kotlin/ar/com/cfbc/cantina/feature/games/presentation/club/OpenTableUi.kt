package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit_with

data class OpenTableUi(
    val id: Long,
    val opener: UiText,
    val description: UiText,
    /** «Sentarme con Rubén». */
    val sitText: UiText,
)

internal fun OpenTable.toOpenTableUi() =
    OpenTableUi(
        id = id,
        opener = openerName.orSomeone(),
        description = description(),
        sitText =
            openerName?.let { UiText.Resource(Res.string.club_sit_with, listOf(it)) }
                ?: UiText.Resource(Res.string.club_sit_short),
    )
