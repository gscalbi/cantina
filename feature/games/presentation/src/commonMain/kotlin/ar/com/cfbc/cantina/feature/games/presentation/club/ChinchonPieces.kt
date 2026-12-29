package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.getValue
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonView
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonStack
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonTableUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.HAND_SIZE
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me
import kotlinx.coroutines.flow.first

private object DeckSpec {
    /** Los comodines del mazo son el 1 y el 2. */
    const val JOKERS = 2
}

/**
 * Las cartas de la mesa entre gente, para verlas ir de un lugar a otro. El servidor no dice cuáles están tapadas: en su
 * lugar va una inventada, que se dibuja boca abajo. Cuando se da vuelta, la verdadera sigue con su clave.
 */
@Suppress("TooManyFunctions") // Una por cada forma en que una carta cambia de lugar.
internal class ChinchonPieces {
    private var shown: ClubTable? = null
    private var invented = 0
    private var stock = emptyList<Card>()
    private var pile = emptyList<Card>()
    private var pileCount = 0
    private var mine = emptySet<Card>()
    private val keys = mutableMapOf<Card, Card>()
    private val hands = mutableMapOf<ChinchonPlayer, List<Card>>()

    /** La que dejó tapada quien cortó. */
    var cutCard: Card? = null
        private set

    val table: ChinchonTableUi
        get() = ChinchonTableUi(stock, pile.takeLast(ChinchonStack.SHOWN), pileCount, keys = keys.toMap())

    /** Las de los demás. */
    val othersCards: Map<ChinchonPlayer, List<Card>> get() = hands.toMap()

    /** Muestra lo que cambió hasta [table] o, si es otra mano o la primera que se ve, cómo está. */
    fun show(table: ClubTable) {
        val view = table.chinchon ?: return
        val before = shown
        if (before?.version == table.version) return
        shown = table
        if (before != null && table.isSameHandAs(before)) follow(view, table.lastMove) else deal(view, table.lastMove)
    }

    private fun deal(
        view: ChinchonView,
        lastMove: LastMove?,
    ) {
        stock = List(ChinchonStack.SHOWN) { hiddenCard() }
        pile = emptyList()
        pileCount = 0
        cutCard = null
        keys.clear()
        hands.clear()
        settle(view)
        val turn = view.turn
        val hasDrawn = lastMove?.kind == MoveKind.DRAW_FROM_STOCK || lastMove?.kind == MoveKind.DRAW_FROM_PILE
        if (turn != null && turn != Me && hasDrawn) hands[turn] = hands.getValue(turn) + hiddenCard()
    }

    /** Lo que cambió hasta [view], que terminó con [lastMove]. */
    private fun follow(
        view: ChinchonView,
        lastMove: LastMove?,
    ) {
        followMine(view, lastMove)
        val player = lastMove?.let { ChinchonPlayer.entries[it.seat] }
        if (player != null && player in hands) {
            when (lastMove.kind) {
                MoveKind.DRAW_FROM_STOCK -> {
                    drawFromStock(player)
                }

                MoveKind.DRAW_FROM_PILE -> {
                    drawFromPile(player)
                }

                MoveKind.DISCARD -> {
                    view.pileTop?.let { throwCard(player, it) }
                }

                MoveKind.CUT -> {
                    cutCard = takeFrom(player, thrown = null)
                }

                else -> {}
            }
        }
        settle(view)
    }

    private fun followMine(
        view: ChinchonView,
        lastMove: LastMove?,
    ) {
        (view.cards - mine).forEach { card ->
            if (card in pile) removeFromPile(card) else keys[card] = nextOfStock()
        }
        if (lastMove?.kind == MoveKind.CUT && lastMove.seat == 0) cutCard = (mine - view.cards.toSet()).firstOrNull()
    }

    private fun drawFromStock(player: ChinchonPlayer) {
        hands[player] = hands.getValue(player) + nextOfStock()
    }

    private fun drawFromPile(player: ChinchonPlayer) {
        val card = pile.lastOrNull() ?: return drawFromStock(player)
        removeFromPile(card)
        hands[player] = hands.getValue(player) + card
    }

    private fun throwCard(
        player: ChinchonPlayer,
        card: Card,
    ) {
        keys[card] = takeFrom(player, card).key
        addToPile(card)
    }

    /** Si jugó la máquina, robó y tiró a la vez. De las tapadas da lo mismo cuál: no se sabe. */
    private fun takeFrom(
        player: ChinchonPlayer,
        thrown: Card?,
    ): Card {
        if (hands.getValue(player).size <= HAND_SIZE) drawFromStock(player)
        val hand = hands.getValue(player)
        val card = hand.find { it == thrown } ?: hand.last { it.isHidden || it == hand.last() }
        hands[player] = hand - card
        return card
    }

    /** Lo que se perdió de ver, por ejemplo sin conexión, aparece como está. */
    private fun settle(view: ChinchonView) {
        val top = view.pileTop
        when {
            top == null -> {
                pile = emptyList()
                pileCount = 0
            }

            top !in pile -> {
                addToPile(top)
            }

            else -> {
                pile = pile.take(pile.indexOf(top) + 1)
            }
        }
        val others = view.players - Me
        hands.keys.retainAll(others.toSet())
        others.forEach { player ->
            val hand = hands[player].orEmpty()
            val size = if (player == view.turn) hand.size.coerceIn(HAND_SIZE, HAND_SIZE + 1) else HAND_SIZE
            hands[player] = hand.take(size) + List(maxOf(0, size - hand.size)) { hiddenCard() }
        }
        mine = view.cards.toSet()
    }

    private fun addToPile(card: Card) {
        pile = pile - card + card
        pileCount++
    }

    private fun removeFromPile(card: Card) {
        pile = pile.takeWhile { it != card }
        pileCount--
    }

    private fun nextOfStock(): Card {
        val next = stock.first()
        stock = stock.drop(1) + hiddenCard()
        return next
    }

    private fun hiddenCard(): Card = Card.Joker(id = DeckSpec.JOKERS + ++invented)

    private val Card.isHidden: Boolean get() = this is Card.Joker && id > DeckSpec.JOKERS

    private val Card.key: Card get() = keys[this] ?: this
}

/** Si todavía es la mano de [before], aunque recién haya terminado. */
internal fun ClubTable.isSameHandAs(before: ClubTable): Boolean =
    chinchon?.handResult != null || before.chinchon?.handResult == null
