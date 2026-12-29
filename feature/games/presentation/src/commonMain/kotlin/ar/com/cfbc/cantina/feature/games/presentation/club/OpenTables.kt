package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val REFRESH_MILLIS = 5_000L

/** Las mesas abiertas, que se vuelven a pedir cada pocos segundos mientras alguien las mira. */
internal fun GameTablesRemoteDataSource.watchOpenTables(sessionId: String): Flow<Result<List<OpenTable>, TableError>> =
    flow {
        while (true) {
            emit(openTables(sessionId))
            delay(REFRESH_MILLIS)
        }
    }
