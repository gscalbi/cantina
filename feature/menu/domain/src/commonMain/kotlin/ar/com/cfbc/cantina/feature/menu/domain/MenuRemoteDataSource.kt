package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result

/** La carta se mira sin ingresar. */
interface MenuRemoteDataSource {
    /** La última carta recibida, para que una pantalla se vea entera desde el primer cuadro. `null` si no llegó. */
    val latest: Menu?

    suspend fun getMenu(): Result<Menu, DataError.Network>
}
