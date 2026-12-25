package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
import kotlinx.serialization.Serializable

/** Sin crear ni borrar: la cantina edita lo que ya está en la carta. */
private object Limits {
    const val NAME_LENGTH = 80
    const val DESCRIPTION_LENGTH = 300

    /** Tope de cordura contra un cero de más, en centavos (1.000.000 de pesos). No es una decisión de producto. */
    const val PRICE_CENTS = 100_000_000L
}

@Serializable
data class ChangeShopRequest(
    val isOpen: Boolean,
    val version: Long,
)

@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val version: Long,
)

/** `version` es la que la cantina vio al abrir la edición. */
@Serializable
data class ChangeProductRequest(
    val version: Long,
    val name: String? = null,
    val description: String? = null,
    val priceCents: Long? = null,
    val inStock: Boolean? = null,
)

fun ShopState.toShopDto() = ShopDto(isOpen = isOpen, version = version)

/** `null` si hay algo inválido o si no cambia nada. El precio entra como `Long` en centavos (PAY-1). */
fun ChangeProductRequest.toProductEdit(): ProductEdit? {
    val name = name?.trim()
    val description = description?.trim()
    val valid =
        (name == null || (name.length in 1..Limits.NAME_LENGTH && name.isPostgresText())) &&
            (
                description == null ||
                    (description.length <= Limits.DESCRIPTION_LENGTH && description.isPostgresText())
            ) &&
            (priceCents == null || priceCents in 1..Limits.PRICE_CENTS) &&
            (name != null || description != null || priceCents != null || inStock != null)
    return if (valid) ProductEdit(name, description, priceCents?.let(::Money), inStock) else null
}

/** Postgres no guarda el carácter NUL en un `text`: sin este filtro la edición terminaría en un 500. */
private fun String.isPostgresText() = '\u0000' !in this
