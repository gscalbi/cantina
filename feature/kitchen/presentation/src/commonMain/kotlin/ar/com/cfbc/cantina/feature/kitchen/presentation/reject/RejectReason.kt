package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_reason_closed
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_reason_other
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_reason_out_of_stock
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_reason_too_far
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_text_closed
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_text_out_of_stock
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_text_too_far

/** Los motivos del diseño. Con [OTHER] la cantina escribe el suyo. */
enum class RejectReason {
    OUT_OF_STOCK,
    TOO_FAR,
    CLOSED,
    OTHER,
}

internal fun RejectReason.toLabel() =
    UiText.Resource(
        when (this) {
            RejectReason.OUT_OF_STOCK -> Res.string.reject_reason_out_of_stock
            RejectReason.TOO_FAR -> Res.string.reject_reason_too_far
            RejectReason.CLOSED -> Res.string.reject_reason_closed
            RejectReason.OTHER -> Res.string.reject_reason_other
        },
    )

/** La frase que lee el cliente. `null` con [RejectReason.OTHER]: la escribe la cantina. */
internal fun RejectReason.toCustomerText() =
    when (this) {
        RejectReason.OUT_OF_STOCK -> UiText.Resource(Res.string.reject_text_out_of_stock)
        RejectReason.TOO_FAR -> UiText.Resource(Res.string.reject_text_too_far)
        RejectReason.CLOSED -> UiText.Resource(Res.string.reject_text_closed)
        RejectReason.OTHER -> null
    }
