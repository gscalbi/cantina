package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.presentation.UiText

data class TableCodeState(
    val code: String = "",
    val error: UiText? = null,
    val isSending: Boolean = false,
)

sealed interface TableCodeAction {
    data class OnCodeChange(
        val code: String,
    ) : TableCodeAction

    data object OnSitClick : TableCodeAction
}

sealed interface TableCodeEvent {
    data object Seated : TableCodeEvent
}
