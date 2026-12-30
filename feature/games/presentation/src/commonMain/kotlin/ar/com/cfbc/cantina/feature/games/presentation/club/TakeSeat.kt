package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.isLostAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private val SeatPatience = 10.seconds

/**
 * Pide una silla con [request]. Si se pierde la respuesta pudo haberse sentado igual, y la partida empezar: busca la
 * mesa mientras se mira la pantalla, sin pedirla de nuevo. Si tarda, avisa con [onFailure] y la sigue buscando.
 *
 * @return si hay una mesa para mostrar. Si no, ya avisó con [onFailure], una sola vez.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun CurrentTable.takeSeat(
    isWatched: Flow<Boolean>,
    request: suspend CurrentTable.() -> EmptyResult<TableError>,
    onFailure: suspend (TableError) -> Unit,
): Boolean {
    val result = request()
    if (result !is Result.Failure || result.hasTable) return true
    var isTold = false
    val tell =
        suspend {
            if (!isTold) {
                isTold = true
                onFailure(result.error)
            }
        }
    val isSeated =
        result.error.isLostAnswer &&
            isWatched.mapLatest { isWatched -> if (isWatched) find(onSlow = tell) else null }.filterNotNull().first()
    if (!isSeated) tell()
    return isSeated
}

private suspend fun CurrentTable.find(onSlow: suspend () -> Unit): Boolean =
    coroutineScope {
        val slow =
            launch {
                delay(SeatPatience)
                onSlow()
            }
        find().also { slow.cancel() }
    }
