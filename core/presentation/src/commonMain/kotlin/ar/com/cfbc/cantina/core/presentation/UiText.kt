package ar.com.cfbc.cantina.core.presentation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** MVI-9: texto para mostrar que sale de un recurso o que es siempre dinámico. */
sealed interface UiText {
    data class DynamicString(
        val value: String,
    ) : UiText

    class Resource(
        val id: StringResource,
        val args: List<Any> = emptyList(),
    ) : UiText

    @Composable
    fun asString(): String =
        when (this) {
            is DynamicString -> value
            is Resource -> stringResource(id, *args.toTypedArray())
        }

    suspend fun asStringAsync(): String =
        when (this) {
            is DynamicString -> value
            is Resource -> getString(id, *args.toTypedArray())
        }
}
