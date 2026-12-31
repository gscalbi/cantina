package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_address
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_closed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_phone_empty
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_phone_invalid
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_review
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_hint_change
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_hint_exact
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_hint_missing
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_hint_tender_empty
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_unavailable
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftState
import ar.com.cfbc.cantina.feature.menu.presentation.order.toOrderLineUi

private object PhoneSpec {
    const val MIN_DIGITS = 8
    const val MAX_DIGITS = 15
    val Allowed = Regex("[0-9 +()\\-]+")
}

internal fun ConfirmState.withDraft(draft: OrderDraftState): ConfirmState {
    val total = draft.subtotal + draft.fee
    val tenderMoney = tender.toTender()
    return copy(
        lines = draft.lines.map { it.toOrderLineUi() },
        isPickup = draft.isPickup,
        formattedSubtotal = draft.subtotal.format(),
        formattedFee = draft.fee.format(),
        formattedTotal = total.format(),
        tenderHint = tenderHint(tenderMoney, total),
        tenderError =
            tenderHint(tenderMoney, total)
                .takeIf { tenderError != null && tenderMoney != null && tenderMoney.cents < total.cents },
        addressError = addressError.takeIf { !draft.isPickup },
    )
}

/** Con el mismo criterio del servidor, que es quien decide: acá solo se avisa antes de enviar. */
internal fun isValidPhone(phone: String): Boolean =
    phone.trim().let {
        it.matches(PhoneSpec.Allowed) &&
            it.count(Char::isDigit) in PhoneSpec.MIN_DIGITS..PhoneSpec.MAX_DIGITS
    }

internal fun ConfirmState.validated(draft: OrderDraftState): ConfirmState? {
    val total = draft.subtotal + draft.fee
    val tenderMoney = tender.toTender()
    val withErrors =
        copy(
            addressError = addressErrorText().takeIf { !draft.isPickup && address.isBlank() },
            phoneError = phoneErrorText(phone).takeIf { !isValidPhone(phone) },
            tenderError =
                tenderHint(
                    tenderMoney,
                    total,
                ).takeIf { !payOnline && tenderMoney != null && tenderMoney.cents < total.cents },
        )
    return withErrors.takeIf { it.addressError != null || it.phoneError != null || it.tenderError != null }
}

internal fun addressErrorText(): UiText = UiText.Resource(Res.string.confirm_error_address)

internal fun phoneErrorText(phone: String): UiText =
    UiText.Resource(
        if (phone.isBlank()) Res.string.confirm_error_phone_empty else Res.string.confirm_error_phone_invalid,
    )

/** Cuánto sobra o falta si paga con [tender]. Sin monto, paga justo. */
internal fun tenderHint(
    tender: Money?,
    total: Money,
): UiText? {
    if (tender == null) return UiText.Resource(Res.string.confirm_hint_tender_empty)
    val difference = tender.cents - total.cents
    return when {
        difference < 0 -> UiText.Resource(Res.string.confirm_hint_missing, listOf(Money(-difference).format()))
        difference > 0 -> UiText.Resource(Res.string.confirm_hint_change, listOf(Money(difference).format()))
        else -> UiText.Resource(Res.string.confirm_hint_exact)
    }
}

internal fun OrderProblem.isCatalogChange() = this == OrderProblem.PRICE_CHANGED || this == OrderProblem.OUT_OF_STOCK

/** Un rechazo que no se arregla aceptando precios nuevos: se marca en el campo que corresponde. */
internal fun ConfirmState.refusedBy(
    problem: OrderProblem,
    draft: OrderDraftState,
): ConfirmState =
    when (problem) {
        OrderProblem.INVALID_PHONE -> {
            copy(phoneError = phoneErrorText(phone))
        }

        OrderProblem.MISSING_ADDRESS -> {
            copy(addressError = addressErrorText())
        }

        OrderProblem.INSUFFICIENT_TENDER -> {
            copy(tenderError = tenderHint(tender.toTender(), draft.subtotal + draft.fee))
        }

        OrderProblem.MERCADO_PAGO_UNAVAILABLE -> {
            copy(
                acceptsMercadoPago = false,
                payOnline = false,
                sendError = UiText.Resource(Res.string.payment_unavailable),
            )
        }

        OrderProblem.SHOP_CLOSED -> {
            copy(sendError = UiText.Resource(Res.string.confirm_error_closed))
        }

        OrderProblem.OUT_OF_STOCK,
        OrderProblem.PRICE_CHANGED,
        OrderProblem.INVALID_ITEMS,
        OrderProblem.INVALID_DELIVERY_INSTRUCTIONS,
        OrderProblem.IDEMPOTENCY_KEY_REUSED,
        -> {
            copy(sendError = UiText.Resource(Res.string.confirm_error_review))
        }
    }

/** Compara el pedido armado con el precio nuevo, línea por línea: [OrderQuote.lines] va en el mismo orden. */
internal fun OrderDraftState.changesFrom(quote: OrderQuote): OrderChangesUi {
    val pairs = lines.zip(quote.lines)
    val changed =
        pairs.mapNotNull { (line, quoted) ->
            val previous = line.product.unitPrice(line.selectedOptions)
            if (quoted.inStock && quoted.unitPrice == previous) {
                null
            } else {
                val ui = line.toOrderLineUi()
                ChangedLineUi(
                    productId = ui.productId,
                    name = ui.name,
                    dish = ui.dish,
                    options = ui.options,
                    formattedPreviousUnitPrice = previous.format(),
                    formattedNewUnitPrice = quoted.unitPrice.format().takeIf { quoted.inStock },
                )
            }
        }
    val remaining = pairs.filter { (_, quoted) -> quoted.inStock }
    val subtotal = remaining.fold(Money.Zero) { sum, (line, quoted) -> sum + quoted.unitPrice * line.quantity }
    val fee = if (isPickup) Money.Zero else quote.deliveryFee
    return OrderChangesUi(
        changed = changed,
        remaining =
            remaining.map { (line, quoted) ->
                line.toOrderLineUi().copy(formattedPrice = (quoted.unitPrice * line.quantity).format())
            },
        formattedFee = fee.format(),
        formattedPreviousTotal = (this.subtotal + this.fee).format(),
        formattedNewTotal = (subtotal + fee).format(),
    )
}
