package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** La hoja que se abre sobre una pantalla, como el menú «⋮» de una partida. Se cierra al tocar afuera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CantinaSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        CantinaSheetContent(title, content)
    }
}

/** Lo que va adentro de [CantinaSheet], suelto para los previews. */
@Composable
fun CantinaSheetContent(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        content()
    }
}

/** La pregunta antes de dejar un partido. Seguir es lo primero, y también lo que pasa al cerrarla. */
@Composable
fun LeaveMatchSheet(
    title: String,
    text: String,
    stayText: String,
    leaveText: String,
    onLeaveClick: () -> Unit,
    onDismiss: () -> Unit,
) = CantinaSheet(title = title, onDismiss = onDismiss) {
    LeaveMatchContent(text, stayText, leaveText, onLeaveClick, onDismiss)
}

@Composable
private fun LeaveMatchContent(
    text: String,
    stayText: String,
    leaveText: String,
    onLeaveClick: () -> Unit,
    onStayClick: () -> Unit,
) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
    PrimaryButton(text = stayText, onClick = onStayClick, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    OutlineButton(
        text = leaveText,
        onClick = onLeaveClick,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        isDanger = true,
    )
}

@Preview
@Composable
private fun LeaveMatchSheetPreview() {
    CantinaTheme {
        CantinaSheetContent("¿Cerrar sesión?") {
            LeaveMatchContent("Si cerrás sesión, perdés la partida.", "Seguir jugando", "Cerrar sesión", {}, {})
        }
    }
}
