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
}
