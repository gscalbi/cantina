package ar.com.cfbc.cantina.feature.games.domain

/** Todo lo que [player] puede saber del partido. Las cartas de los demás están solo en [handResult]. */
data class ChinchonView(
    val rules: ChinchonRules,
    val player: ChinchonPlayer,
    val scores: Map<ChinchonPlayer, Int>,
    /** Los que juegan esta mano, en orden: el primero es la mano y el último, quien reparte. */
    val players: List<ChinchonPlayer>,
    /** Quién tiene que jugar; `null` si terminó la mano o el partido. */
    val turn: ChinchonPlayer?,
    /** Las que tiene en la mano, con la recién robada al final. Vacío si ya quedó afuera. */
    val cards: List<Card>,
    /** La carta a la vista del pozo; `null` si alguien acaba de tomar la única. */
    val pileTop: Card?,
    val handResult: ChinchonHandResult?,
    val winner: ChinchonPlayer?,
    val legalMoves: List<ChinchonMove>,
)

fun ChinchonGame.viewFor(player: ChinchonPlayer): ChinchonView =
    ChinchonView(
        rules = rules,
        player = player,
        scores = scores,
        players = hand.players,
        turn = turn,
        cards = hand.cards[player].orEmpty(),
        pileTop = hand.pile.lastOrNull(),
        handResult = hand.result,
        winner = winner,
        legalMoves = legalMoves(player),
    )
