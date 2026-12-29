package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_closed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_full
import org.jetbrains.compose.resources.StringResource

/** [tables] es `null` hasta la primera respuesta. */
@Stable
data class ClubTablesState(
    val tables: List<OpenTableUi>? = null,
    val isOffline: Boolean = false,
    val notice: UiText? = null,
    val isSitting: Boolean = false,
)

data class OpenTableUi(
    val id: Long,
    val opener: UiText,
    val description: UiText,
)

internal fun OpenTable.toOpenTableUi() = OpenTableUi(id, openerName.orSomeone(), description())

/** Por qué hay que elegir otra mesa. */
enum class TablesNotice(
    internal val text: StringResource,
) {
    /** Se completó antes de poder sentarse. */
    TABLE_FULL(Res.string.club_table_full),

    /** Quien la abrió la cerró mientras se esperaba. */
    TABLE_CLOSED(Res.string.club_table_closed),
}

sealed interface ClubTablesAction {
    data class OnSitClick(
        val tableId: Long,
    ) : ClubTablesAction

    data object OnRetryClick : ClubTablesAction
}

sealed interface ClubTablesEvent {
    data object Seated : ClubTablesEvent
}
