package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import org.jetbrains.compose.resources.StringResource

@Stable
data class TrucoState(
    val target: Int = TrucoRules.LONG,
    val rival: RivalUi = machineRival(TrucoLevel.NORMAL),
    val myScore: Int = 0,
    val rivalScore: Int = 0,
    val cards: TrucoCardsUi = TrucoCardsUi(),
    val rivalSays: UiText? = null,
    val iSay: UiText? = null,
    val panel: TrucoPanelUi = TrucoPanelUi(),
    /** Si se juega con tiempo, como contra otra persona. */
    val isTimed: Boolean = false,
    /** `null` mientras no corre el tiempo de nadie. */
    val clock: TurnClockUi? = null,
    val stage: TrucoStage = TrucoStage.PLAYING,
    val sheet: MatchSheet? = null,
) {
    val scores: TrucoScoresUi get() = TrucoScoresUi(myScore, rivalScore, rival.shortName)
}

/** Cómo se nombra a quien está enfrente: suelto, adentro de una frase y donde hay poco lugar. */
data class RivalUi(
    val name: UiText,
    val nameInside: UiText = name,
    val shortName: UiText = name,
    /** Debajo del nombre, como el nivel de la máquina. */
    val detail: UiText? = null,
)

enum class TrucoStage { PLAYING, HAND_OVER, MATCH_OVER }

/** Lo que hay sobre la mesa. Vacío mientras se junta y todavía no se repartió. */
@Stable
data class TrucoCardsUi(
    val mine: List<Card.Numbered> = emptyList(),
    val rivalCount: Int = 0,
    val tricks: List<TrucoTrickUi> = emptyList(),
    /** Las que el rival muestra al final, entre las [rivalCount] que no jugó. */
    val rivalShown: List<Card.Numbered> = emptyList(),
    val isPlayable: Boolean = false,
)

data class TrucoTrickUi(
    val rival: Card.Numbered? = null,
    val mine: Card.Numbered? = null,
    val winner: TrucoPlayer? = null,
)

/** La zona de abajo: qué pasa y qué se puede tocar. En los textos, lo que va entre asteriscos se resalta. */
@Stable
data class TrucoPanelUi(
    val title: UiText? = null,
    val text: UiText? = null,
    /** La última carta del rival, solo para el lector de pantalla. */
    val rivalPlayed: UiText? = null,
    val points: List<TrucoPointsUi> = emptyList(),
    val rows: List<List<TrucoButtonUi>> = emptyList(),
    val isEnabled: Boolean = true,
)

/** Los puntos del partido y de quién son los otros. */
data class TrucoScoresUi(
    val mine: Int,
    val rivals: Int,
    val rivalName: UiText,
)

/** Un renglón de lo que se anotó en la mano. */
data class TrucoPointsUi(
    val label: UiText,
    val isMine: Boolean,
    val points: Int,
    val detail: UiText? = null,
)

data class TrucoButtonUi(
    val text: StringResource,
    val action: TrucoAction,
    val style: CallStyle = CallStyle.Soft,
)
