package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import ar.com.cfbc.cantina.core.domain.Account
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import kotlinx.serialization.Serializable

/** MVI-10: lo que la persona cargó o eligió sobrevive a que Android cierre la app. */
@Serializable
internal data class ConfirmForm(
    val address: String = "",
    val instructions: String = "",
    val isTypingAddress: Boolean = false,
    val phone: String = "",
    val isTypingPhone: Boolean = false,
    val savesForNext: Boolean = true,
    val tender: String = "",
    val payOnline: Boolean? = null,
)

private object FormSpec {
    const val MAX_ADDRESS_LENGTH = 100
    const val MAX_INSTRUCTIONS_LENGTH = 200
    const val MAX_PHONE_LENGTH = 28
}

internal fun ConfirmForm.after(action: ConfirmAction.OnContactEdit): ConfirmForm =
    when (action) {
        is ConfirmAction.OnAddressChange -> {
            copy(address = action.address.take(FormSpec.MAX_ADDRESS_LENGTH), isTypingAddress = true)
        }

        is ConfirmAction.OnInstructionsChange -> {
            copy(
                instructions = action.instructions.take(FormSpec.MAX_INSTRUCTIONS_LENGTH),
                isTypingAddress = true,
            )
        }

        is ConfirmAction.OnPhoneChange -> {
            copy(phone = action.phone.take(FormSpec.MAX_PHONE_LENGTH), isTypingPhone = true)
        }

        is ConfirmAction.OnContactSelect -> {
            choosing(action.kind, action.contact)
        }

        is ConfirmAction.OnOtherContactClick -> {
            choosing(action.kind, contact = null, isTyping = true)
        }

        is ConfirmAction.OnSaveForNextChange -> {
            copy(savesForNext = action.savesForNext)
        }
    }

/** Usa [contact], o queda en blanco para escribir si es `null`. */
internal fun ConfirmForm.choosing(
    kind: ContactKind,
    contact: SavedContact?,
    isTyping: Boolean = false,
): ConfirmForm =
    when (kind) {
        ContactKind.ADDRESS -> {
            copy(
                address = contact?.value.orEmpty(),
                instructions = contact?.instructions.orEmpty(),
                isTypingAddress = isTyping,
            )
        }

        ContactKind.PHONE -> {
            copy(phone = contact?.value.orEmpty(), isTypingPhone = isTyping)
        }
    }

/** Lo escrito y lo elegido se respetan; si no hay, o lo elegido ya no está en [account], va el predeterminado. */
internal fun ConfirmForm.withDefaults(account: Account): ConfirmForm {
    val keepsAddress = isTypingAddress || account.addresses.findAddress(address, instructions) != null
    val keepsPhone = isTypingPhone || account.phones.findPhone(phone) != null
    val withAddress = if (keepsAddress) this else choosing(ContactKind.ADDRESS, account.addresses.firstOrNull())
    return if (keepsPhone) withAddress else withAddress.choosing(ContactKind.PHONE, account.phones.firstOrNull())
}

internal fun ConfirmState.showing(form: ConfirmForm): ConfirmState =
    copy(
        address = form.address,
        instructions = form.instructions,
        isTypingAddress = form.isTypingAddress,
        phone = form.phone,
        isTypingPhone = form.isTypingPhone,
        savesForNext = form.savesForNext,
        tender = form.tender,
    )
