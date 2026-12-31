package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Category
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.presentation.clockTime
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_cancelled
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_at
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_payment_checking
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_payment_declined
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_payment_pending
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_rejected
import ar.com.cfbc.cantina.feature.menu.presentation.isGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.order.FollowedOrder
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menu.presentation.toGarnish
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource

@Immutable
data class CategoryUi(
    val id: String,
    val name: String,
    val products: List<ProductUi>,
)

/**
 * [garnish] es la guarnición que viene marcada, la que se ve en la carta. Con [hasExtras] alguna opción suma plata y el
 * precio es «desde».
 */
@Immutable
data class ProductUi(
    val id: String,
    val name: String,
    val description: String,
    val formattedPrice: String,
    val inStock: Boolean,
    val dish: DishArt?,
    val garnish: Garnish?,
    val hasOptions: Boolean = false,
    val hasExtras: Boolean = false,
)

internal fun Category.toCategoryUi() = CategoryUi(id, name, products.map { it.toProductUi() })

internal fun Product.toProductUi() =
    ProductUi(
        id = id,
        name = name,
        description = description,
        formattedPrice = price.format(),
        inStock = inStock,
        dish = id.toDishArt(),
        garnish =
            optionGroups
                .firstOrNull { it.isGarnish() }
                ?.options
                ?.firstOrNull()
                ?.id
                ?.toGarnish(),
        hasOptions = optionGroups.isNotEmpty(),
        hasExtras = optionGroups.any { group -> group.options.any { it.extra.cents > 0 } },
    )

internal fun FollowedOrder.toActiveOrderUi(timeZone: TimeZone): ActiveOrderUi {
    val order = order ?: return ActiveOrderUi(id, UiText.Resource(Res.string.menu_follow_order, listOf(id)))
    val time = order.createdAt?.clockTime(timeZone)
    return ActiveOrderUi(
        id = id,
        title = UiText.Resource(order.followTitle()),
        detail =
            if (time == null) {
                UiText.Resource(Res.string.menu_follow_order, listOf(id))
            } else {
                UiText.Resource(Res.string.menu_follow_order_at, listOf(id, time))
            },
        scene = order.followScene(),
        dish =
            order.lines
                .firstOrNull()
                ?.productId
                ?.toDishArt(),
    )
}

private fun PlacedOrder.followTitle(): StringResource =
    when (confirmedStatus) {
        // Con Mercado Pago sin acreditar, la cantina todavía no lo tiene.
        null -> {
            when (payment?.status) {
                PaymentStatus.PENDING -> Res.string.menu_follow_payment_pending
                PaymentStatus.DECLINED -> Res.string.menu_follow_payment_declined
                else -> Res.string.menu_follow_payment_checking
            }
        }

        OrderStatus.RECEIVED -> {
            Res.string.menu_follow_received
        }

        OrderStatus.IN_KITCHEN -> {
            Res.string.menu_follow_kitchen
        }

        OrderStatus.ON_THE_WAY -> {
            Res.string.menu_follow_on_the_way
        }

        OrderStatus.READY_FOR_PICKUP -> {
            Res.string.menu_follow_ready
        }

        OrderStatus.DELIVERED -> {
            Res.string.menu_follow_delivered
        }

        OrderStatus.REJECTED -> {
            Res.string.menu_follow_rejected
        }

        OrderStatus.CANCELLED -> {
            Res.string.menu_follow_cancelled
        }
    }

private fun PlacedOrder.followScene(): OrderScene? =
    when (confirmedStatus) {
        null, OrderStatus.RECEIVED -> OrderScene.Received
        OrderStatus.IN_KITCHEN -> OrderScene.Cooking
        OrderStatus.ON_THE_WAY -> OrderScene.OnTheWay
        OrderStatus.READY_FOR_PICKUP -> OrderScene.ReadyForPickup
        OrderStatus.DELIVERED -> OrderScene.Delivered
        OrderStatus.REJECTED, OrderStatus.CANCELLED -> null
    }
