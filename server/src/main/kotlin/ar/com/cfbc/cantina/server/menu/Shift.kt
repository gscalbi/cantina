package ar.com.cfbc.cantina.server.menu

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

internal val ArgentinaZone: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

private object Week {
    const val SHIFTS_PER_DAY = 2
    const val DAY_MINUTES = 24 * 60
    const val MINUTES = 7 * DAY_MINUTES
}

/** Un turno del día en que abre. Si cierra antes de la hora en que abre, termina al día siguiente. */
data class Shift(
    val weekday: DayOfWeek,
    val opensAt: LocalTime,
    val closesAt: LocalTime,
)

/** Hasta dos por día y sin superponerse, tampoco con el que viene del día anterior. Pueden ser seguidos. */
internal fun List<Shift>.isValidWeek(): Boolean {
    val ranges = map { it.minutesOfWeek() }.sortedBy { it.first }
    val nextStarts = ranges.drop(1).map { it.first } + ranges.take(1).map { it.first + Week.MINUTES }
    return none { it.opensAt == it.closesAt } &&
        groupBy { it.weekday }.values.all { it.size <= Week.SHIFTS_PER_DAY } &&
        ranges.zip(nextStarts).all { (range, nextStart) -> range.second <= nextStart }
}

/**
 * Si [time] cae en un turno que empieza hoy o en el que empezó ayer y pasa de medianoche. La hora de cierre también
 * vale.
 */
internal fun List<Shift>.isOpenAt(
    time: Instant,
    now: Instant,
): Boolean {
    val today = now.toJavaInstant().atZone(ArgentinaZone).toLocalDate()
    return listOf(today.minusDays(1), today).any { day ->
        filter { it.weekday == day.dayOfWeek }.any { shift ->
            val closingDay = if (shift.closesAt < shift.opensAt) day.plusDays(1) else day
            val opening = day.atTime(shift.opensAt).atZone(ArgentinaZone).toInstant()
            val closing = closingDay.atTime(shift.closesAt).atZone(ArgentinaZone).toInstant()
            time in opening.toKotlinInstant()..closing.toKotlinInstant()
        }
    }
}

/** Apertura y cierre en minutos desde el lunes a las 00:00. */
private fun Shift.minutesOfWeek(): Pair<Int, Int> {
    val dayStart = weekday.ordinal * Week.DAY_MINUTES
    val closingDay = if (closesAt < opensAt) dayStart + Week.DAY_MINUTES else dayStart
    return dayStart + opensAt.minuteOfDay to closingDay + closesAt.minuteOfDay
}

private val LocalTime.minuteOfDay get() = toSecondOfDay() / 60
