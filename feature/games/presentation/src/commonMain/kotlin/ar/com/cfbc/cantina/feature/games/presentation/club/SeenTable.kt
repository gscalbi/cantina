package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.feature.games.domain.ClubTable

/** Lo último que se mostró de la mesa del club, solo en memoria: al reabrirla se avisa lo que pasó mientras tanto. */
class SeenTable {
    internal var table: ClubTable? = null
        private set

    /** La versión de la mesa para la que se mandó la última jugada. */
    internal var playedVersion: Long? = null

    internal fun show(next: ClubTable) {
        if (next.id != table?.id) playedVersion = null
        table = next
    }
}
