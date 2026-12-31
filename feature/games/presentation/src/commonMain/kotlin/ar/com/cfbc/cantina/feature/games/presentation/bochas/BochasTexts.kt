package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_normal
import org.jetbrains.compose.resources.StringResource

/** Contra la máquina, quien usa la app es siempre el primero. */
internal val Me = BochasPlayer.ONE
internal val Rival = BochasPlayer.TWO

internal val BochasLevel.label: StringResource
    get() =
        when (this) {
            BochasLevel.EASY -> Res.string.setup_easy
            BochasLevel.NORMAL -> Res.string.setup_normal
            BochasLevel.HARD -> Res.string.setup_hard
        }
