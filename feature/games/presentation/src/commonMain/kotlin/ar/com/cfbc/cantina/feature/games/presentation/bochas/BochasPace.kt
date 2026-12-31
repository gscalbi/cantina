package ar.com.cfbc.cantina.feature.games.presentation.bochas

/** Las pausas del partido. */
internal object BochasPace {
    /** La máquina piensa mientras la cámara vuelve y se lee cómo salió el tiro anterior. */
    const val MACHINE = 1_400L

    /** Para leer por qué se anuló antes de sacar la bocha. */
    const val VOID = 1_900L

    /** Cuánto queda el cartel en el turno propio. */
    const val NOTE = 2_400L

    /** Un toque apurado no saltea cómo terminó la mano. */
    const val HASTY_TAP = 500L
}
