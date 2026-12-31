package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Las mesas abiertas de los demás, que se vuelven a pedir cada [pause] mientras alguien las mira; `null` sin haber
 * ingresado.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun GameTablesRemoteDataSource.watchOpenTables(
    sessionStorage: SessionStorage,
    isWatched: Flow<Boolean>,
    pause: Duration = 5.seconds,
): Flow<Result<List<OpenTable>, TableError>?> =
    combine(sessionStorage.session.map { it?.id }, isWatched, ::Pair)
        .distinctUntilChanged()
        .flatMapLatest { (sessionId, isWatched) ->
            when {
                sessionId == null -> {
                    flowOf(null)
                }

                isWatched -> {
                    flow {
                        while (true) {
                            emit(openTables(sessionId))
                            delay(pause)
                        }
                    }
                }

                else -> {
                    emptyFlow()
                }
            }
        }

/** La primera que espera gente para [game], si se sabe de alguna. */
internal fun Result<List<OpenTable>, TableError>?.firstFor(game: CardGame): OpenTableUi? =
    (this as? Result.Success)?.data?.find { it.settings.game == game }?.toOpenTableUi()
