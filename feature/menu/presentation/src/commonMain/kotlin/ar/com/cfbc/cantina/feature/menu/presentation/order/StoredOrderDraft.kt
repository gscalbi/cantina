package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Cómo queda el pedido en el teléfono. Se guarda tal como se vio, con el plato entero: no depende de la red. El de una
 * cuenta va en [owned], y por fuera queda el del invitado, con el formato de siempre.
 */
@Serializable
internal data class StoredOrderDraft(
    val lines: List<StoredLine> = emptyList(),
    val isPickup: Boolean = false,
    val deliveryFeeCents: Long = 0,
    val owned: OwnedDraft? = null,
) {
    @Serializable
    data class OwnedDraft(
        val ownerId: Long,
        val draft: StoredOrderDraft,
    )

    @Serializable
    data class StoredLine(
        val product: StoredProduct,
        val selectedOptions: Map<String, String>,
        val note: String,
        val quantity: Int,
    )

    @Serializable
    data class StoredProduct(
        val id: String,
        val name: String,
        val description: String,
        val priceCents: Long,
        val inStock: Boolean,
        val groups: List<StoredGroup>,
    )

    @Serializable
    data class StoredGroup(
        val id: String,
        val name: String,
        val options: List<StoredOption>,
    )

    @Serializable
    data class StoredOption(
        val id: String,
        val name: String,
        val extraCents: Long,
    )
}

private val DraftJson = Json { ignoreUnknownKeys = true }

internal fun OrderDraftState.encode(): String = DraftJson.encodeToString(toStored())

/** Un pedido guardado que ya no se puede leer se descarta: es mejor uno vacío que una app que no abre. */
internal fun String.decodeOrderDraft(): OrderDraftState? = decodeSavedDrafts()?.guest

/** `null` si no hay nada que guardar. */
internal fun SavedDrafts.encode(): String? {
    val own =
        ownerId?.takeIf { owned.lines.isNotEmpty() }?.let { StoredOrderDraft.OwnedDraft(it, owned.toStored()) }
    if (own == null && guest.lines.isEmpty()) return null
    return DraftJson.encodeToString(guest.toStored().copy(owned = own))
}

internal fun String.decodeSavedDrafts(): SavedDrafts? =
    try {
        val stored = DraftJson.decodeFromString<StoredOrderDraft>(this)
        SavedDrafts(stored.toDraft(), stored.owned?.draft?.toDraft() ?: OrderDraftState(), stored.owned?.ownerId)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun OrderDraftState.toStored() =
    StoredOrderDraft(
        lines =
            lines.map { line ->
                StoredOrderDraft.StoredLine(
                    product =
                        with(line.product) {
                            StoredOrderDraft.StoredProduct(
                                id = id,
                                name = name,
                                description = description,
                                priceCents = price.cents,
                                inStock = inStock,
                                groups =
                                    optionGroups.map { group ->
                                        StoredOrderDraft.StoredGroup(
                                            id = group.id,
                                            name = group.name,
                                            options =
                                                group.options.map {
                                                    StoredOrderDraft.StoredOption(it.id, it.name, it.extra.cents)
                                                },
                                        )
                                    },
                            )
                        },
                    selectedOptions = line.selectedOptions,
                    note = line.note,
                    quantity = line.quantity,
                )
            },
        isPickup = isPickup,
        deliveryFeeCents = deliveryFee.cents,
    )

private fun StoredOrderDraft.toDraft() =
    OrderDraftState(
        lines =
            lines.map { line ->
                OrderLine(
                    product =
                        with(line.product) {
                            Product(
                                id = id,
                                name = name,
                                description = description,
                                price = Money(priceCents),
                                inStock = inStock,
                                optionGroups =
                                    groups.map { group ->
                                        OptionGroup(
                                            id = group.id,
                                            name = group.name,
                                            options =
                                                group.options.map {
                                                    ProductOption(
                                                        it.id,
                                                        it.name,
                                                        Money(it.extraCents),
                                                    )
                                                },
                                        )
                                    },
                            )
                        },
                    selectedOptions = line.selectedOptions,
                    note = line.note,
                    quantity = line.quantity.coerceIn(1, OrderLineSpec.MAX_QUANTITY),
                )
            },
        isPickup = isPickup,
        deliveryFee = Money(deliveryFeeCents),
    )
