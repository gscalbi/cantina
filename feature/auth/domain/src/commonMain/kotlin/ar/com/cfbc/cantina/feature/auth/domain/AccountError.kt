package ar.com.cfbc.cantina.feature.auth.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Error

/** Por qué no se guardó un cambio o no se eliminó la cuenta. */
sealed interface AccountError : Error {
    data class Network(
        val error: DataError.Network,
    ) : AccountError

    data class Refused(
        val problem: AccountProblem,
    ) : AccountError
}

/** Los motivos del servidor, con el mismo nombre. */
enum class AccountProblem {
    INVALID_NAME,
    INVALID_LABEL,
    INVALID_PHONE,
    MISSING_ADDRESS,
    INVALID_DELIVERY_INSTRUCTIONS,
    NOT_FOUND,
    DUPLICATE,
    LIMIT_REACHED,
    ORDER_IN_PROGRESS,
    REFUND_PENDING,
}
