package ar.com.cfbc.cantina.core.domain

import kotlin.jvm.JvmInline

/** PAY-1: la plata va en centavos, nunca en `Double`. */
@JvmInline
value class Money(
    val cents: Long,
) {
    operator fun plus(other: Money) = Money(cents + other.cents)

    operator fun times(quantity: Int) = Money(cents * quantity)

    companion object {
        val Zero = Money(0)
    }
}
