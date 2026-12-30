package ar.com.cfbc.cantina.feature.games.presentation.truco

/** Las pausas de la mesa. Las de `design/app/NOTAS.md`, más el tiempo para leer un canto. */
internal object TrucoPace {
    /** La pantalla termina de aparecer antes de repartir. */
    const val BEFORE_DEAL = 350L
    const val DEAL = 1_000L
    const val AFTER_CARD = 600L
    const val AFTER_TRICK = 700L
    const val AFTER_HAND = 900L
    const val SPEECH = 1_600L
    const val GATHER = 560L

    /** Un toque apurado, pensado para lo que había antes, no juega lo que acaba de aparecer. */
    const val HASTY_TAP = 500L

    /** Una carta de la máquina se contesta apenas llega a la mesa: no cambia nada de lo que se toca. */
    const val CARD_LANDS = 260L
}
