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

/** `version` es la que la cantina vio. Tiene que venir al menos uno de los otros dos. */
@Serializable
data class ChangeShopRequest(
    val version: Long,
    val isOpen: Boolean? = null,
    val deliveryFeeCents: Long? = null,
)

@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val deliveryFeeCents: Long,
    val version: Long,
)

/**
 * `version` es la que la cantina vio al abrir la edición. `optionPrices` trae el precio final de cada opción del grupo
 * que fija el precio: van todas, y sin `priceCents`.
 */
@Serializable
data class ChangeProductRequest(
    val version: Long,
    val name: String? = null,
    val description: String? = null,
    val priceCents: Long? = null,
    val inStock: Boolean? = null,
    val optionPrices: List<OptionPriceDto>? = null,
)

@Serializable
data class OptionPriceDto(
    val optionId: String,
    val priceCents: Long,
)

fun ShopState.toShopDto() = ShopDto(isOpen = isOpen, deliveryFeeCents = deliveryFee.cents, version = version)

/** `null` si hay algo inválido o si no cambia nada. Con 0, el envío es gratis. */
fun ChangeShopRequest.toShopEdit(): ShopEdit? {
    val valid =
        (deliveryFeeCents == null || deliveryFeeCents in 0..Limits.PRICE_CENTS) &&
            (isOpen != null || deliveryFeeCents != null)
    return if (valid) ShopEdit(isOpen, deliveryFeeCents?.let(::Money)) else null
}

/** `null` si hay algo inválido o si no cambia nada. El precio entra como `Long` en centavos (PAY-1). */
fun ChangeProductRequest.toProductEdit(): ProductEdit? {
    if (!hasValidPrices()) return null
    val edit =
        ProductEdit(
            name = name?.trim(),
            description = description?.trim(),
            price = priceCents?.let(::Money),
            inStock = inStock,
            optionPrices = optionPrices?.associate { it.optionId to Money(it.priceCents) },
        )
    val valid =
        edit.name.fits(1..Limits.NAME_LENGTH) &&
            edit.description.fits(0..Limits.DESCRIPTION_LENGTH) &&
            edit != ProductEdit(name = null, description = null, price = null, inStock = null, optionPrices = null)
    return edit.takeIf { valid }
}

/** Lo que se puede revisar sin mirar la carta: un precio, o el de varias opciones sin repetir ninguna. */
private fun ChangeProductRequest.hasValidPrices(): Boolean =
    if (optionPrices == null) {
        priceCents == null || priceCents in 1..Limits.PRICE_CENTS
    } else {
        priceCents == null &&
            optionPrices.isNotEmpty() &&
            optionPrices.all { it.priceCents in 1..Limits.PRICE_CENTS } &&
            optionPrices.distinctBy { it.optionId }.size == optionPrices.size
    }

/** Postgres no guarda el carácter NUL en un `text`: sin este filtro la edición terminaría en un 500. */
private fun String?.fits(length: IntRange) = this == null || (this.length in length && '\u0000' !in this)
