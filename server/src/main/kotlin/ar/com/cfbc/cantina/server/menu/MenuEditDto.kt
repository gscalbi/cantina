package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.order.isValidPhone
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalTime

private object Limits {
    const val NAME_LENGTH = 80
    const val DESCRIPTION_LENGTH = 300
    const val NOTICE_LENGTH = 140

    /** Tope de cordura contra un cero de más, en centavos (1.000.000 de pesos). No es una decisión de producto. */
    const val PRICE_CENTS = 100_000_000L
}

private val TimeOfDay = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")

/**
 * `version` es la que la cantina vio. Tiene que venir al menos uno de los otros. `phone`, `notice` y `dishOfTheDayId`
 * vacíos borran lo que había; `shifts` trae la semana completa.
 */
@Serializable
data class ChangeShopRequest(
    val version: Long,
    val isOpen: Boolean? = null,
    val deliveryFeeCents: Long? = null,
    val phone: String? = null,
    val notice: String? = null,
    val dishOfTheDayId: String? = null,
    val shifts: List<ShiftDto>? = null,
)

@Serializable
data class ShopDto(
    val isOpen: Boolean,
    val deliveryFeeCents: Long,
    val version: Long,
    val phone: String?,
    val notice: String?,
    val dishOfTheDayId: String?,
    val shifts: List<ShiftDto>,
)

/** `version` es la de la cantina: con ella, repetir un envío no agrega el producto dos veces. */
@Serializable
data class CreateProductRequest(
    val version: Long,
    val categoryId: String,
    val name: String,
    val description: String = "",
    val priceCents: Long,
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
    val isRetired: Boolean? = null,
    val optionPrices: List<OptionPriceDto>? = null,
)

@Serializable
data class OptionPriceDto(
    val optionId: String,
    val priceCents: Long,
)

fun Shop.toShopDto() =
    ShopDto(
        isOpen = isOpen,
        deliveryFeeCents = deliveryFee.cents,
        version = version,
        phone = phone,
        notice = notice,
        dishOfTheDayId = dishOfTheDayId,
        shifts = shifts.map { it.toShiftDto() },
    )

/** `null` si hay algo inválido o si no cambia nada. Con 0, el envío es gratis. */
fun ChangeShopRequest.toShopEdit(): ShopEdit? {
    if (deliveryFeeCents != null && deliveryFeeCents !in 0..Limits.PRICE_CENTS) return null
    val week = shifts?.mapNotNull { it.toShift() }
    val edit =
        ShopEdit(
            isOpen = isOpen,
            deliveryFee = deliveryFeeCents?.let(::Money),
            phone = phone?.trim(),
            notice = notice?.trim(),
            dishOfTheDayId = dishOfTheDayId,
            shifts = week,
        )
    val valid =
        (edit.phone.isNullOrEmpty() || isValidPhone(edit.phone)) &&
            edit.notice.fits(0..Limits.NOTICE_LENGTH) &&
            (week == null || (week.size == shifts.size && week.isValidWeek())) &&
            edit != ShopEdit()
    return edit.takeIf { valid }
}

private fun ShiftDto.toShift(): Shift? {
    val valid = weekday in 1..DayOfWeek.entries.size && opensAt.matches(TimeOfDay) && closesAt.matches(TimeOfDay)
    return if (valid) Shift(DayOfWeek.of(weekday), LocalTime.parse(opensAt), LocalTime.parse(closesAt)) else null
}

/** `null` si hay algo inválido. Si la categoría existe se sabe recién al guardarlo. */
fun CreateProductRequest.toNewProduct(): NewProduct? {
    if (priceCents !in 1..Limits.PRICE_CENTS) return null
    val product = NewProduct(categoryId, name.trim(), description.trim(), Money(priceCents))
    val valid =
        product.name.fits(1..Limits.NAME_LENGTH) &&
            product.description.fits(0..Limits.DESCRIPTION_LENGTH)
    return product.takeIf { valid }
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
            isRetired = isRetired,
            optionPrices = optionPrices?.associate { it.optionId to Money(it.priceCents) },
        )
    val valid =
        edit.name.fits(1..Limits.NAME_LENGTH) &&
            edit.description.fits(0..Limits.DESCRIPTION_LENGTH) &&
            edit != ProductEdit()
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
