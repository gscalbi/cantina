package ar.com.cfbc.cantina.core.presentation

import ar.com.cfbc.cantina.core.domain.Money

private object MoneyFormatSpec {
    const val CENTS_PER_PESO = 100
}

/** `$ 9.800` o `$ 9.800,50`: puntos de mil y coma decimal, sin depender del idioma del teléfono. */
fun Money.format(): String {
    val pesos = cents / MoneyFormatSpec.CENTS_PER_PESO
    val rest = cents % MoneyFormatSpec.CENTS_PER_PESO
    val grouped =
        pesos
            .toString()
            .reversed()
            .chunked(3)
            .joinToString(".")
            .reversed()
    return if (rest == 0L) "$ $grouped" else "$ $grouped,${rest.toString().padStart(2, '0')}"
}
