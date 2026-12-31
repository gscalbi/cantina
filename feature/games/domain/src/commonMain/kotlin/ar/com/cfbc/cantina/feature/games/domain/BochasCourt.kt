package ar.com.cfbc.cantina.feature.games.domain

/**
 * La cancha, en metros. Es más corta que la de reglamento (24 m) y las bochas son más grandes, para que se vean en el
 * teléfono. [Spot.x] va de tabla a tabla y [Spot.y] desde la cabecera de quien tira hasta la del fondo.
 */
object BochasCourt {
    const val WIDTH = 4.0
    const val LENGTH = 15.0

    /** Desde acá se tira. Una bocha que vuelve hasta antes de esta línea se anula. */
    const val THROW_LINE = 2.5

    /** Mitad de cancha: el bochín tiene que pasarla, y si una jugada lo trae de vuelta se anula la mano. */
    const val MIDDLE = 7.5

    /** El bochín no puede quedar más allá al tirarlo. */
    const val BOCHIN_LIMIT = 14.4

    /** Lo que tiene que separarse el bochín de las tablas laterales al tirarlo. */
    const val BOCHIN_SIDE_GAP = 0.2

    const val BOCHA_RADIUS = 0.19
    const val BOCHIN_RADIUS = 0.09

    /** De donde sale la bocha. */
    val HAND = Spot(x = WIDTH / 2, y = 1.15)

    /** Dónde lo pone el juez si no se lo tiró bien. */
    val DEFAULT_BOCHIN = Spot(x = WIDTH / 2, y = 14.3)
}

/** Un lugar en el piso de la cancha: el centro de lo que está apoyado ahí. */
data class Spot(
    val x: Double,
    val y: Double,
)
