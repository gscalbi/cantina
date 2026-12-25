package ar.com.cfbc.cantina.server

import kotlin.jvm.JvmInline

/** PAY-1: la plata se guarda en centavos con `Long`. */
@JvmInline
value class Money(
    val cents: Long,
) {
    init {
        require(cents >= 0) { "Money cannot be negative" }
    }

    operator fun plus(other: Money) = Money(Math.addExact(cents, other.cents))

    operator fun times(quantity: Int) = Money(Math.multiplyExact(cents, quantity.toLong()))

    companion object {
        val Zero = Money(0)
    }
}
