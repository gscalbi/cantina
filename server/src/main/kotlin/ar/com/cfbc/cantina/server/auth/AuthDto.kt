package ar.com.cfbc.cantina.server.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NonceDto(
    val nonce: String,
)

@Serializable
data class GoogleLoginRequest(
    val idToken: String,
)

@Serializable
data class DevLoginRequest(
    val account: DevAccount,
)

@Serializable
enum class DevAccount {
    @SerialName("customer")
    CUSTOMER,

    @SerialName("staff")
    STAFF,
}

@Serializable
data class RefreshRequest(
    val refreshToken: String,
)

@Serializable
enum class RoleDto {
    @SerialName("customer")
    CUSTOMER,

    @SerialName("staff")
    STAFF,
}

@Serializable
data class SessionDto(
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresInSeconds: Long,
    val userId: Long,
    val email: String,
    val role: RoleDto,
)

@Serializable
data class MeDto(
    val email: String,
    val role: RoleDto,
)

fun Role.toRoleDto() =
    when (this) {
        Role.CUSTOMER -> RoleDto.CUSTOMER
        Role.STAFF -> RoleDto.STAFF
    }
