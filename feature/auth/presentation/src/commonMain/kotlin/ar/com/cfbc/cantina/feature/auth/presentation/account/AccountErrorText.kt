package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountProblem
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_duplicate_address
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_duplicate_phone
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_empty
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_limit
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_phone
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_blocked

/** ERR-5: qué decirle a la persona cuando no se hizo el cambio en su cuenta. */
internal fun AccountError.toAccountUiText(kind: ContactKind? = null): UiText =
    when (this) {
        is AccountError.Network -> error.toUiText()
        is AccountError.Refused -> problem.toAccountUiText(kind)
    }

private fun AccountProblem.toAccountUiText(kind: ContactKind?): UiText =
    when (this) {
        AccountProblem.INVALID_PHONE -> {
            UiText.Resource(Res.string.contact_error_phone)
        }

        AccountProblem.MISSING_ADDRESS -> {
            UiText.Resource(Res.string.contact_error_empty)
        }

        AccountProblem.DUPLICATE -> {
            UiText.Resource(
                if (kind == ContactKind.ADDRESS) {
                    Res.string.contact_error_duplicate_address
                } else {
                    Res.string.contact_error_duplicate_phone
                },
            )
        }

        AccountProblem.LIMIT_REACHED -> {
            UiText.Resource(Res.string.contact_error_limit)
        }

        AccountProblem.ORDER_IN_PROGRESS, AccountProblem.REFUND_PENDING -> {
            UiText.Resource(Res.string.delete_account_blocked)
        }

        AccountProblem.NOT_FOUND -> {
            DataError.Network.NOT_FOUND.toUiText()
        }

        AccountProblem.INVALID_NAME,
        AccountProblem.INVALID_LABEL,
        AccountProblem.INVALID_DELIVERY_INSTRUCTIONS,
        -> {
            DataError.Network.BAD_REQUEST.toUiText()
        }
    }

/** No se sabe si el servidor lo guardó: corresponde la pantalla «No se pudo guardar». */
internal fun AccountError.isConnectionProblem() =
    this is AccountError.Network && error != DataError.Network.UNAUTHORIZED
