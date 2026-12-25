package ar.com.cfbc.cantina.feature.auth.data

import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class NonceDto(
    val nonce: String,
)

@Serializable
internal data class GoogleLoginRequest(
    val idToken: String,
)

@Serializable
internal data class DevLoginRequest(
    val account: DevAccountDto,
)

@Serializable
internal enum class DevAccountDto {
    @SerialName("customer")
    CUSTOMER,

    @SerialName("staff")
    STAFF,
}

internal fun DevAccount.toDevAccountDto() =
    when (this) {
        DevAccount.CUSTOMER -> DevAccountDto.CUSTOMER
        DevAccount.STAFF -> DevAccountDto.STAFF
    }
