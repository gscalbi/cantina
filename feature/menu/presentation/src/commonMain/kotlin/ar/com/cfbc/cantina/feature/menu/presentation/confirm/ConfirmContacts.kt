package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import ar.com.cfbc.cantina.core.domain.AddressPlace
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_new_address
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_new_address_and_phone
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_new_instructions
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_new_instructions_and_phone
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_new_phone

/** El nombre con que se guarda un teléfono desde Confirmar: el primero y los que siguen. */
private object PhoneLabel {
    const val FIRST = "Mi celular"
    const val OTHER = "Otro"
}

private val Whitespace = Regex("\\s+")

private fun String?.normalized() = orEmpty().trim().lowercase().replace(Whitespace, " ")

/** Con el mismo criterio con que el servidor rechaza un repetido: sin contar mayúsculas ni espacios de más. */
internal fun List<SavedContact>.findAddress(
    street: String,
    instructions: String,
): SavedContact? =
    find {
        it.value.normalized() == street.normalized() && it.instructions.normalized() == instructions.normalized()
    }

/** Un teléfono es el mismo si tiene los mismos números. */
internal fun List<SavedContact>.findPhone(number: String): SavedContact? =
    find { it.value.filter(Char::isDigit) == number.filter(Char::isDigit) }

internal val ConfirmState.savedAddress: SavedContact? get() = addresses?.findAddress(address, instructions)

internal val ConfirmState.savedPhone: SavedContact? get() = phones?.findPhone(phone)

/** Lo que se escribió para este pedido y no está en la cuenta. Vacío si no se sabe qué hay guardado. */
internal fun ConfirmState.newContacts(): Map<ContactKind, SavedContact> =
    buildMap {
        val hasAddress = !isPickup && address.isNotBlank()
        if (addresses != null && hasAddress && savedAddress == null) {
            val place = if (addresses.isEmpty()) AddressPlace.HOME else AddressPlace.OTHER
            put(ContactKind.ADDRESS, newContact(place.label, address, instructions))
        }
        if (phones != null && phone.isNotBlank() && savedPhone == null) {
            put(ContactKind.PHONE, newContact(if (phones.isEmpty()) PhoneLabel.FIRST else PhoneLabel.OTHER, phone))
        }
    }

/** Sin `isDefault`: el servidor deja como predeterminado solo al primero de la lista. */
private fun newContact(
    label: String,
    value: String,
    instructions: String = "",
) = SavedContact(
    id = null,
    label = label,
    value = value.trim(),
    instructions = instructions.trim().ifEmpty { null },
    isDefault = false,
)

/** Qué hay de nuevo para «Guardar para la próxima», o `null` si no hay nada que guardar. */
internal fun ConfirmState.newContactsText(): UiText? {
    val new = newContacts()
    val hasPhone = ContactKind.PHONE in new
    val isKnownStreet = addresses.orEmpty().any { it.value.normalized() == address.normalized() }
    val text =
        when {
            ContactKind.ADDRESS !in new -> Res.string.confirm_new_phone.takeIf { hasPhone }
            isKnownStreet && hasPhone -> Res.string.confirm_new_instructions_and_phone
            isKnownStreet -> Res.string.confirm_new_instructions
            hasPhone -> Res.string.confirm_new_address_and_phone
            else -> Res.string.confirm_new_address
        }
    return text?.let { UiText.Resource(it) }
}
