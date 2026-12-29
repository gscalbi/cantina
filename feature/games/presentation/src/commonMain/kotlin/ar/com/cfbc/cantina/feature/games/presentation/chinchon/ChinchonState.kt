package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet

@Stable
data class ChinchonState(
    val target: Int = ChinchonRules.LONG,
    /** En el orden en que juegan. La primera es quien usa la app. */
    val seats: List<ChinchonSeatUi> = emptyList(),
    val table: ChinchonTableUi = ChinchonTableUi(),
    val step: ChinchonStep = ChinchonStep.WAITING,
    /** La que va a tirar. */
    val selected: Card? = null,
    val canCut: Boolean = false,
    /** A quién le toca, o quién cortó. */
    val sign: UiText? = null,
    /** Lo que va entre asteriscos se resalta. */
    val text: UiText? = null,
    val handOver: ChinchonHandOverUi? = null,
    val end: ChinchonEndUi? = null,
    val sheet: MatchSheet? = null,
)

/** Lo que puede hacer ahora quien usa la app. */
enum class ChinchonStep { WAITING, DRAWING, THROWING }

/** Un jugador de la mesa y las cartas que tiene en la mano. Las de los demás se dibujan tapadas. */
@Stable
data class ChinchonSeatUi(
    val name: UiText,
    val points: Int,
    val cards: List<Card> = emptyList(),
    val isOut: Boolean = false,
    val isPlaying: Boolean = false,
)

/** Los montones y los juegos ligados. Vacío mientras se junta y todavía no se repartió. */
@Stable
data class ChinchonTableUi(
    /** La próxima del mazo y la que le sigue, tapadas. */
    val stock: List<Card> = emptyList(),
    /** Las últimas del pozo: la última está a la vista. */
    val pile: List<Card> = emptyList(),
    /** Cuántas hay en el pozo. */
    val pileCount: Int = 0,
    /** La que quedó tapada sobre el pozo al cortar. */
    val cutCard: Card? = null,
    /** Los juegos ligados de quien usa la app, sin contar la carta que va a tirar. */
    val melds: List<List<Card>> = emptyList(),
    /** Las que no se pueden tirar en este turno. */
    val blocked: Set<Card> = emptySet(),
    /** Se está repartiendo. */
    val isFresh: Boolean = false,
)

/** El fin de la mano. Con [isLast] también terminó el partido. */
@Stable
data class ChinchonHandOverUi(
    val title: UiText,
    val text: UiText,
    val players: List<ChinchonResultUi>,
    val isLast: Boolean,
)

/** Lo que bajó un jugador y la cuenta de sus puntos. */
@Stable
data class ChinchonResultUi(
    val name: UiText,
    val sum: UiText,
    val notes: List<UiText>,
    val melds: List<ChinchonMeldUi>,
    val loose: List<Card>,
)

/** Un juego sobre la mesa. [added] son las que acomodaron. */
@Stable
data class ChinchonMeldUi(
    val cards: List<Card>,
    val added: Set<Card>,
)

@Stable
data class ChinchonEndUi(
    val hasWon: Boolean,
    val title: UiText,
    val text: UiText,
    /** De menos a más puntos. Vacío si se ganó con chinchón: ahí los puntos no cuentan. */
    val standings: List<ChinchonStandingUi>,
)

data class ChinchonStandingUi(
    val name: UiText,
    val points: UiText,
    val isMine: Boolean,
)
