package ar.com.cfbc.cantina.core.data.session

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Lo que devuelven `POST /auth/google`, `/auth/dev` y `/auth/refresh`. */
@Serializable
data class SessionDto(
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val role: RoleDto,
)

@Serializable
enum class RoleDto {
    @SerialName("customer")
    CUSTOMER,

    @SerialName("staff")
    STAFF,
}

@Serializable
internal data class RefreshRequest(
    val refreshToken: String,
)

fun SessionDto.toAuthSession(provider: SignInProvider) =
    AuthSession(
        accessToken = accessToken,
        refreshToken = refreshToken,
        email = email,
        role =
            when (role) {
                RoleDto.CUSTOMER -> Role.CUSTOMER
                RoleDto.STAFF -> Role.STAFF
            },
        provider = provider,
    )
