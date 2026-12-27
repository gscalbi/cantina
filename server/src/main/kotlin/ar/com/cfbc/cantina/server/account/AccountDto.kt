package ar.com.cfbc.cantina.server.account

import kotlinx.serialization.Serializable

/** Las listas empiezan por el predeterminado y siguen en el orden en que se guardaron. */
@Serializable
internal data class AccountDto(
    val firstName: String?,
    val lastName: String?,
    val email: String,
    val addresses: List<SavedAddressDto>,
    val phones: List<SavedPhoneDto>,
)

@Serializable
internal data class SavedAddressDto(
    val id: Long,
    val label: String,
    val street: String,
    val instructions: String?,
    val isDefault: Boolean,
)

@Serializable
internal data class SavedPhoneDto(
    val id: Long,
    val label: String,
    val number: String,
    val isDefault: Boolean,
)

@Serializable
internal data class NameRequest(
    val firstName: String,
    val lastName: String? = null,
)

/** @property isDefault `false` no le saca el lugar al predeterminado: para cambiarlo se elige otro. */
@Serializable
internal data class SavedAddressRequest(
    val label: String,
    val street: String,
    val instructions: String? = null,
    val isDefault: Boolean = false,
)

/** @property isDefault `false` no le saca el lugar al predeterminado: para cambiarlo se elige otro. */
@Serializable
internal data class SavedPhoneRequest(
    val label: String,
    val number: String,
    val isDefault: Boolean = false,
)

/** @property problem el código de [AccountProblem], en minúsculas. */
@Serializable
internal data class AccountProblemDto(
    val problem: String,
)

internal fun NameRequest.toPersonName() = PersonName(firstName.trim(), lastName?.trim()?.ifEmpty { null })

internal fun SavedAddressRequest.toSavedAddress(id: Long?) =
    SavedAddress(id, label.trim(), street.trim(), instructions?.trim()?.ifEmpty { null }, isDefault)

internal fun SavedPhoneRequest.toSavedPhone(id: Long?) = SavedPhone(id, label.trim(), number.trim(), isDefault)

internal fun Account.toAccountDto() =
    AccountDto(
        firstName = firstName,
        lastName = lastName,
        email = email,
        addresses =
            addresses.map { SavedAddressDto(checkNotNull(it.id), it.label, it.street, it.instructions, it.isDefault) },
        phones = phones.map { SavedPhoneDto(checkNotNull(it.id), it.label, it.number, it.isDefault) },
    )

internal fun AccountProblem.toAccountProblemDto() = AccountProblemDto(name.lowercase())
