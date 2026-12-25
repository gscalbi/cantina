package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result

/** La carta se mira sin ingresar. */
interface MenuRemoteDataSource {
    suspend fun getMenu(): Result<Menu, DataError.Network>
}
