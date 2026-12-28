package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountProblem
import ar.com.cfbc.cantina.core.domain.AddressPlace
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.presentation.account.isConnectionProblem
import ar.com.cfbc.cantina.feature.auth.presentation.account.toAccountUiText
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_empty
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

private object ContactSpec {
    const val MAX_LABEL_LENGTH = 40
    const val MAX_ADDRESS_LENGTH = 100
    const val MAX_PHONE_LENGTH = 28
    const val MAX_INSTRUCTIONS_LENGTH = 200

    /** Lo que se guarda si el teléfono queda sin nombre. */
    const val UNNAMED_PHONE = "Otro"
}

/** MVI-10: lo que se está escribiendo sobrevive a que Android cierre la app. */
@Serializable
private data class ContactForm(
    val label: String,
    val value: String,
    val instructions: String,
    val isDefault: Boolean,
    val isDefaultLocked: Boolean,
)

/** Agrega o cambia una dirección o un teléfono. Si no se pudo guardar, lo escrito queda. */
class ContactViewModel(
    private val kind: ContactKind,
    private val id: Long?,
    private val currentAccount: CurrentAccount,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var form by savedStateHandle.saved { initialForm() }

    private val _state = MutableStateFlow(ContactState(kind, canRemove = id != null).showing(form))
    val state: StateFlow<ContactState> = _state.asStateFlow()

    private val eventChannel = Channel<ContactEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: ContactAction) {
        when (action) {
            is ContactAction.OnPlaceSelect -> {
                edit { it.copy(label = action.place.label) }
            }

            is ContactAction.OnLabelChange -> {
                edit { it.copy(label = action.label.take(ContactSpec.MAX_LABEL_LENGTH)) }
            }

            is ContactAction.OnValueChange -> {
                val limit =
                    if (kind == ContactKind.ADDRESS) ContactSpec.MAX_ADDRESS_LENGTH else ContactSpec.MAX_PHONE_LENGTH
                edit { it.copy(value = action.value.take(limit)) }
            }

            is ContactAction.OnInstructionsChange -> {
                edit { it.copy(instructions = action.instructions.take(ContactSpec.MAX_INSTRUCTIONS_LENGTH)) }
            }

            is ContactAction.OnDefaultChange -> {
                edit { it.copy(isDefault = action.isDefault) }
            }

            ContactAction.OnSaveClick -> {
                save()
            }
        }
    }

    private fun initialForm(): ContactForm {
        val existing = currentAccount.value?.contacts(kind).orEmpty()
        val contact = existing.find { it.id == id }
        val isDefault = contact?.isDefault ?: existing.isEmpty()
        val newLabel =
            when {
                kind == ContactKind.PHONE -> ""
                existing.isEmpty() -> AddressPlace.HOME.label
                else -> AddressPlace.OTHER.label
            }
        return ContactForm(
            label = contact?.label ?: newLabel,
            value = contact?.value.orEmpty(),
            instructions = contact?.instructions.orEmpty(),
            isDefault = isDefault,
            isDefaultLocked = isDefault,
        )
    }

    private fun edit(change: (ContactForm) -> ContactForm) {
        form = change(form)
        _state.update { it.copy(valueError = null, error = null).showing(form) }
    }

    private fun ContactState.showing(form: ContactForm) =
        copy(
            place = AddressPlace.of(form.label).takeIf { kind == ContactKind.ADDRESS },
            label = form.label,
            value = form.value,
            instructions = form.instructions,
            isDefault = form.isDefault,
            isDefaultLocked = form.isDefaultLocked,
        )

    private fun save() {
        if (_state.value.isSaving) return
        val contact =
            SavedContact(
                id = id,
                label = form.label.trim().ifEmpty { ContactSpec.UNNAMED_PHONE },
                value = form.value.trim(),
                instructions = form.instructions.trim().ifEmpty { null },
                isDefault = form.isDefault,
            )
        if (contact.value.isEmpty()) {
            _state.update { it.copy(valueError = UiText.Resource(Res.string.contact_error_empty)) }
            return
        }
        _state.update { it.copy(isSaving = true, valueError = null, error = null) }
        viewModelScope.launch {
            currentAccount
                .change { save(it, kind, contact) }
                .onSuccess { eventChannel.send(ContactEvent.Saved) }
                .onFailure { showFailure(it) }
        }
    }

    private suspend fun showFailure(error: AccountError) {
        val text = error.toAccountUiText(kind)
        val isConnection = error.isConnectionProblem()
        val isAboutValue = error is AccountError.Refused && error.problem in ValueProblems
        _state.update {
            it.copy(
                isSaving = false,
                valueError = text.takeIf { isAboutValue },
                error = text.takeUnless { isAboutValue || isConnection },
            )
        }
        if (isConnection) eventChannel.send(ContactEvent.SaveFailed)
        // Pudo guardarse sin que llegara la respuesta, o cambiar desde otro teléfono: la lista se pone al día.
        if (error is AccountError.Refused) currentAccount.refresh()
    }

    private companion object {
        val ValueProblems =
            setOf(AccountProblem.INVALID_PHONE, AccountProblem.MISSING_ADDRESS, AccountProblem.DUPLICATE)
    }
}
