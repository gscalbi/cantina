package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_attempts
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_wrong
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TableCodeViewModel(
    private val savedState: SavedStateHandle,
    private val currentTable: CurrentTable,
) : ViewModel() {
    private val _state = MutableStateFlow(TableCodeState(code = savedState[CODE_KEY] ?: ""))
    val state: StateFlow<TableCodeState> = _state.asStateFlow()

    private val eventChannel = Channel<TableCodeEvent>()
    val events = eventChannel.receiveAsFlow()

    private var seating: Job? = null

    fun onAction(action: TableCodeAction) {
        when (action) {
            is TableCodeAction.OnCodeChange -> change(action.code)
            TableCodeAction.OnSitClick -> sit()
        }
    }

    /** Pegado con espacios vale igual. */
    private fun change(text: String) {
        val code = text.filter { it in '0'..'9' }.take(CODE_LENGTH)
        savedState[CODE_KEY] = code
        _state.update { it.copy(code = code, error = null) }
    }

    private fun sit() {
        val current = _state.value
        if (current.isSending) return
        if (current.code.length < CODE_LENGTH) {
            _state.update { it.copy(error = UiText.Resource(Res.string.club_code_short)) }
            return
        }
        _state.update { it.copy(isSending = true, error = null) }
        seating?.cancel()
        seating =
            viewModelScope.launch {
                val isSeated =
                    currentTable.takeSeat(_state.isWatched, { sitWithCode(current.code) }) { error ->
                        _state.update { it.copy(error = error.toCodeText(), isSending = false) }
                    }
                if (isSeated) eventChannel.send(TableCodeEvent.Seated)
                _state.update { it.copy(isSending = false) }
            }
    }

    private companion object {
        const val CODE_KEY = "code"
        const val CODE_LENGTH = 6
    }
}

private fun TableError.toCodeText(): UiText =
    when {
        this is TableError.Refused && problem == TableProblem.NOT_FOUND -> {
            UiText.Resource(Res.string.club_code_wrong)
        }

        this == TableError.Network(DataError.Network.TOO_MANY_REQUESTS) -> {
            UiText.Resource(Res.string.club_code_attempts)
        }

        else -> {
            toUiText()
        }
    }
