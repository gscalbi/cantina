package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.data.networking.get
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import io.ktor.client.HttpClient

class KtorMenuRemoteDataSource(
    private val httpClient: HttpClient,
) : MenuRemoteDataSource {
    override var latest: Menu? = null
        private set

    override suspend fun getMenu(): Result<Menu, DataError.Network> =
        httpClient.get<MenuDto>("/menu").map { it.toMenu() }.onSuccess { latest = it }
}
