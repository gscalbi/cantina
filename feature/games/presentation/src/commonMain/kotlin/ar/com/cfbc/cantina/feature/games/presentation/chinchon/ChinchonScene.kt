package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLayout
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonView
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi

/**
 * El partido como lo ve quien usa la app, contra la máquina o entre gente: las reglas y los textos salen de acá.
 * [cards] son sus cartas como las fue acomodando, con la recién robada al final, y [rivals], cómo se llaman los demás.
 */
internal data class ChinchonScene(
    val view: ChinchonView,
    val cards: List<Card>,
    val rivals: Map<ChinchonPlayer, RivalUi>,
) {
    /** Se termina para quien usa la app cuando alguien gana o cuando se pasa, aunque los demás puedan seguir. */
    val isOver: Boolean get() = view.winner != null || view.scores.getValue(Me) > view.rules.target
}

/** Las que siguen en la mano no cambian de lugar; las nuevas van al final. */
internal fun List<Card>.keepingPlaceIn(cards: List<Card>): List<Card> = filter { it in cards } + (cards - toSet())

/** La mesa como está en [scene]. [hands] son las cartas de los demás, que se dibujan tapadas. */
internal fun ChinchonState.playing(
    scene: ChinchonScene,
    piles: ChinchonTableUi,
    hands: Map<ChinchonPlayer, List<Card>>,
): ChinchonState {
    val view = scene.view
    val throwable =
        view.legalMoves
            .filterIsInstance<ChinchonMove.Discard>()
            .map { it.card }
            .toSet()
    val step =
        when {
            view.legalMoves.isEmpty() -> ChinchonStep.WAITING
            throwable.isEmpty() -> ChinchonStep.DRAWING
            else -> ChinchonStep.THROWING
        }
    return copy(
        target = view.rules.target,
        seats =
            view.scores.map { (player, points) ->
                ChinchonSeatUi(
                    name = scene.nameOf(player),
                    points = points,
                    cards = if (player == Me) scene.cards else hands[player].orEmpty(),
                    isOut = player !in view.players,
                    isPlaying = player == view.turn,
                )
            },
        table =
            piles.copy(
                blocked = if (step == ChinchonStep.THROWING) scene.cards.toSet() - throwable else emptySet(),
            ),
        step = step,
        sign = scene.turnSign(),
        handOver = null,
    ).selecting(selected?.takeIf { it in throwable }, scene)
}

/** Con [card] elegida para tirar: qué queda ligado, qué queda suelto y si alcanza para cortar. */
internal fun ChinchonState.selecting(
    card: Card?,
    scene: ChinchonScene,
): ChinchonState =
    copy(
        selected = card,
        canCut = scene.view.legalMoves.any { it is ChinchonMove.Cut && it.card == card },
        table = table.copy(melds = ChinchonLayout.bestOf(scene.cards - setOfNotNull(card)).melds),
        text = scene.turnText(card),
    )

/** La mano recién terminada, con la carta que corta sobre el pozo. Los puntos cambian recién en la cuenta. */
internal fun ChinchonState.handEnding(
    playing: ChinchonState,
    cutCard: Card?,
    scene: ChinchonScene,
): ChinchonState =
    playing.copy(
        seats = playing.seats.zip(seats) { new, old -> new.copy(points = old.points, isOut = old.isOut) },
        table = playing.table.copy(cutCard = cutCard),
        sign = scene.handOverSign(),
        text = null,
    )

/** Antes de repartir: quiénes juegan y cuántos puntos tienen. */
internal fun ChinchonState.beforeDeal(): ChinchonState =
    ChinchonState(
        target = target,
        seats = seats.map { it.copy(cards = emptyList(), isPlaying = false) },
        isTimed = isTimed,
        leaveText = leaveText,
    )

/** Repartiendo: ya están las cartas, pero todavía no juega nadie. */
internal fun ChinchonState.dealing(): ChinchonState =
    copy(
        seats = seats.map { it.copy(isPlaying = false) },
        table = table.copy(melds = emptyList(), blocked = emptySet(), isFresh = true),
        step = ChinchonStep.WAITING,
        sign = null,
        text = null,
    )

/** Cambia el orden de la mano propia. */
internal fun ChinchonState.arranged(cards: List<Card>): ChinchonState =
    copy(seats = listOf(seats.first().copy(cards = cards)) + seats.drop(1))
