package ar.com.cfbc.cantina.feature.menu.presentation

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private fun Int.twoDigits() = toString().padStart(2, '0')

/** La hora del teléfono, como `21:05`. */
internal fun Instant.clockTime(timeZone: TimeZone): String {
    val time = toLocalDateTime(timeZone)
    return time.hour.twoDigits() + ":" + time.minute.twoDigits()
}
