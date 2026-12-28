package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountProblem
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.findAddress
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.findPhone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [isListFull]: hay que borrar algo en Mi cuenta para poder guardar. */
data class ContactSaveFailure(
    val orderId: Long,
    val isListFull: Boolean,
)

/**
 * Guarda en la cuenta los datos nuevos de un pedido que ya salió. Si no se puede, el pedido sigue igual y Seguimiento
 * lo avisa con [failure]. Vive solo en memoria.
 */
class ContactSaver(
    private val currentAccount: CurrentAccount,
    private val sessionStorage: SessionStorage,
) {
    private val _failure = MutableStateFlow<ContactSaveFailure?>(null)
    val failure: StateFlow<ContactSaveFailure?> = _failure.asStateFlow()

    suspend fun save(
        orderId: Long,
        contacts: Map<ContactKind, SavedContact>,
    ) {
        val sessionId = sessionStorage.session.value?.id
        for ((kind, contact) in contacts) {
            // Con otra sesión, estos datos son de otra persona.
            if (sessionStorage.session.value?.id != sessionId) return
            val result = currentAccount.change { save(it, kind, contact) }
            if (result is Result.Failure && !isSaved(kind, contact)) {
                val isListFull = result.error == AccountError.Refused(AccountProblem.LIMIT_REACHED)
                _failure.value = ContactSaveFailure(orderId, isListFull)
            }
        }
    }

    /** Pudo guardarse sin que llegara la respuesta, o estar desde otro teléfono. */
    private suspend fun isSaved(
        kind: ContactKind,
        contact: SavedContact,
    ): Boolean {
        if (currentAccount.refresh() is Result.Failure) return false
        val saved = currentAccount.value?.contacts(kind).orEmpty()
        return when (kind) {
            ContactKind.ADDRESS -> saved.findAddress(contact.value, contact.instructions.orEmpty())
            ContactKind.PHONE -> saved.findPhone(contact.value)
        } != null
    }
}
