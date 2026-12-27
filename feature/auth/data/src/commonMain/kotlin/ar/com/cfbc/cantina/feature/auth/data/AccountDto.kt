package ar.com.cfbc.cantina.feature.auth.data

import ar.com.cfbc.cantina.feature.auth.domain.Account
import ar.com.cfbc.cantina.feature.auth.domain.AccountProblem
import ar.com.cfbc.cantina.feature.auth.domain.SavedContact
import kotlinx.serialization.Serializable

@Serializable
internal data class AccountDto(
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String,
    val addresses: List<SavedAddressDto>,
    val phones: List<SavedPhoneDto>,
)

@Serializable
internal data class SavedAddressDto(
    val id: Long,
    val label: String,
    val street: String,
    val instructions: String? = null,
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
    val lastName: String,
)

@Serializable
internal data class SavedAddressRequest(
    val label: String,
    val street: String,
    val instructions: String?,
    val isDefault: Boolean,
)

@Serializable
internal data class SavedPhoneRequest(
    val label: String,
    val number: String,
    val isDefault: Boolean,
)

@Serializable
internal data class AccountProblemDto(
    val problem: String,
)

internal fun AccountDto.toAccount() =
    Account(
        firstName = firstName,
        lastName = lastName,
        email = email,
        addresses = addresses.map { SavedContact(it.id, it.label, it.street, it.instructions, it.isDefault) },
        phones = phones.map { SavedContact(it.id, it.label, it.number, instructions = null, it.isDefault) },
    )

internal fun SavedContact.toAddressRequest() = SavedAddressRequest(label, value, instructions, isDefault)

internal fun SavedContact.toPhoneRequest() = SavedPhoneRequest(label, value, isDefault)

/** `null` si es un motivo que esta versión no conoce. */
internal fun AccountProblemDto.toAccountProblem(): AccountProblem? =
    AccountProblem.entries.find { it.name.equals(problem, ignoreCase = true) }
