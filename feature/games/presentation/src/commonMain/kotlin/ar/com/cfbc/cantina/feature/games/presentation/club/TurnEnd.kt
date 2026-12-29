package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.ZERO
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.TimeMark

/** Hasta cuándo se puede jugar. [isMine]: le toca a quien usa la app. */
internal data class TurnEnd(
    val at: TimeMark,
    val isMine: Boolean,
)

/** El tiempo que queda, segundo a segundo. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<TurnEnd?>.toClock(): Flow<TurnClockUi?> =
    transformLatest { end ->
        if (end == null) {
            emit(null)
        } else {
            do {
                val left = (-end.at.elapsedNow()).coerceAtLeast(Duration.ZERO)
                emit(TurnClockUi(ceil(left.toDouble(DurationUnit.SECONDS)).toInt(), end.isMine))
                delay(1.seconds)
            } while (left > Duration.ZERO)
        }
    }
