package ar.com.cfbc.cantina.core.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.generated.resources.Res
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_conflict
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_disk_full
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_forbidden
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_no_internet
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_not_found
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_request_timeout
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_serialization
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_server
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_too_many_requests
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_unauthorized
import ar.com.cfbc.cantina.core.presentation.generated.resources.error_unknown

/** ERR-5: texto para cada error compartido. */
fun DataError.toUiText(): UiText =
    UiText.Resource(
        when (this) {
            DataError.Network.UNAUTHORIZED -> Res.string.error_unauthorized

            DataError.Network.FORBIDDEN -> Res.string.error_forbidden

            DataError.Network.NOT_FOUND -> Res.string.error_not_found

            DataError.Network.REQUEST_TIMEOUT -> Res.string.error_request_timeout

            DataError.Network.CONFLICT -> Res.string.error_conflict

            DataError.Network.TOO_MANY_REQUESTS -> Res.string.error_too_many_requests

            DataError.Network.NO_INTERNET -> Res.string.error_no_internet

            DataError.Network.SERVER_ERROR -> Res.string.error_server

            DataError.Network.SERIALIZATION -> Res.string.error_serialization

            DataError.Local.DISK_FULL -> Res.string.error_disk_full

            DataError.Network.BAD_REQUEST,
            DataError.Network.UNKNOWN,
            DataError.Local.UNKNOWN,
            -> Res.string.error_unknown
        },
    )
