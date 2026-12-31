package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

enum class BochasLevel {
    /** Arrima casi siempre y se desvía bastante. */
    EASY,

    /** Arrima bien, y a veces bocha si el rival quedó pegado al bochín. */
    NORMAL,

    /** Imagina cómo termina cada tiro, con las bochas que hay en el medio, y elige el que más le conviene. */
    HARD,
}

/**
 * Qué tira la máquina en el turno de [BochasGame.turn], también si toca tirar el bochín. Elige un tiro y después le
 * erra un poco, como una persona. Si no le conviene arriesgar lo que va ganando, tira corto a propósito. Es cálculo
 * puro: se llama fuera del hilo principal.
 */
fun BochasGame.chooseMove(
    level: BochasLevel,
    random: Random,
): BochasMove {
    val player = requireNotNull(turn) { "No es el turno de nadie" }
    val bochin = hand.bochin
    if (hasWonTheMatch) return harmlessMove(random)
    val move =
        when {
            bochin == null -> BochasThrow.BOCHIN.towards(random.nextBochinSpot())
            level == BochasLevel.EASY -> chooseSteadily(player, bochin, BochazoHabits.Easy, random)
            level == BochasLevel.NORMAL -> chooseSteadily(player, bochin, BochazoHabits.Normal, random)
            else -> BochasHardRival(this, player, bochin, random).choose()
        }
    // En Fácil no mira lo que puede perder, salvo el partido.
    return if (level != BochasLevel.EASY && risksPoints(move, level, random)) {
        harmlessMove(random)
    } else {
        move.slipping(random.nextSlip(), level)
    }
}

/** Cuándo bocha quien no imagina cómo termina el tiro: con la rival a menos de [gap] del bochín, y no siempre. */
internal class BochazoHabits(
    val gap: Double,
    val chance: Double,
) {
    companion object {
        val Easy = BochazoHabits(gap = 0.4, chance = 0.15)
        val Normal = BochazoHabits(gap = 0.5, chance = 0.6)

        /** Por cuánto se agranda [gap] cuando no queda otra. */
        const val PRESSED = 1.5

        /** Cuánto antes del centro de la otra cae la bocha al bochar, para darle de lleno y no pasarla por arriba. */
        const val SHORT = 0.25
    }
}

/** Arrima derecho al bochín, sin mirar qué hay en el medio, o bocha la mejor del rival si está muy cerca. */
private fun BochasGame.chooseSteadily(
    player: BochasPlayer,
    bochin: Spot,
    habits: BochazoHabits,
    random: Random,
): BochasMove {
    val target = hand.scoring.filter { it.player != player }.minByOrNull { it.spot.distanceTo(bochin) }
    // Con la última bocha, o si el rival gana el partido con lo que tiene, se anima a bochar desde más lejos.
    val isPressed =
        hand.left.getValue(player) == 1 || scores.getValue(player.rival) + hand.scoring.size >= rules.target
    val gap = if (isPressed) habits.gap * BochazoHabits.PRESSED else habits.gap
    return if (target != null && target.spot.distanceTo(bochin) < gap && random.nextDouble() < habits.chance) {
        BochasThrow.BOCHAZO.towards(target.spot, short = BochazoHabits.SHORT)
    } else {
        BochasThrow.ARRIME.towards(bochin, short = BochasCourt.BOCHA_RADIUS + BochasCourt.BOCHIN_RADIUS)
    }
}

/** Por el medio y sin acercarse a la mitad ni al fondo, para que valga aunque le erre. */
private fun Random.nextBochinSpot() =
    Spot(
        x = BochasCourt.WIDTH / 2 + nextDouble(-BochinZone.SPREAD, BochinZone.SPREAD),
        y = nextDouble(BochinZone.NEAREST, BochinZone.FARTHEST),
    )

private object BochinZone {
    const val SPREAD = 0.7
    const val NEAREST = 9.8
    const val FARTHEST = 12.6
}
