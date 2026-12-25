package ar.com.cfbc.cantina.core.data.session

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Lo que devuelven `POST /auth/google`, `/auth/dev` y `/auth/refresh`. */
@Serializable
data class SessionDto(
    val accessToken: String,
    val refreshToken: String,
    val userId: Long,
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

/** Un ingreso nuevo estrena [id]; una renovación pasa el de la sesión que renueva. */
@OptIn(ExperimentalUuidApi::class)
fun SessionDto.toAuthSession(
    provider: SignInProvider,
    id: String = Uuid.random().toString(),
) = AuthSession(
    id = id,
    accessToken = accessToken,
    refreshToken = refreshToken,
    userId = userId,
    email = email,
    role =
        when (role) {
            RoleDto.CUSTOMER -> Role.CUSTOMER
            RoleDto.STAFF -> Role.STAFF
        },
    provider = provider,
)
