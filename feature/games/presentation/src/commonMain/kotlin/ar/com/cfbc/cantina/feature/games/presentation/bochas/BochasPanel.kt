package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallFlow
import ar.com.cfbc.cantina.core.designsystem.ChoiceButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.presentation.GamePanel
import ar.com.cfbc.cantina.feature.games.presentation.PanelGap
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockLine
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockRoom
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_arrimar
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_bochar
import org.jetbrains.compose.resources.stringResource

/** La cancha no cambia de alto entre un momento y otro: si no, se movería mientras rueda la bocha. */
private val PanelMinHeight = 116.dp

/** Dos renglones, que es lo más que ocupa. */
private val ReasonMinHeight = 48.dp

/** Cómo tirar la bocha y, debajo, cómo se hace o por qué todavía no se puede. Sin bochín van solo los textos. */
@Composable
internal fun ThrowPanel(
    title: String?,
    hint: String,
    kind: BochasThrow,
    canThrow: Boolean,
    isBochinPlaced: Boolean,
    isTimed: Boolean,
    clock: TurnClockUi?,
    courtHeight: Dp?,
    onKindSelect: (BochasThrow) -> Unit,
) {
    GamePanel(tableHeight = courtHeight, minHeight = panelMinHeight(isTimed), pinned = null) {
        ClockSlot(isTimed, clock)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(PanelGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isBochinPlaced) KindButtons(kind, canThrow, onKindSelect)
            // El aviso de que se acaba el tiempo ocupa el lugar del texto: la cancha no se mueve.
            if (clock?.isRunningOut != true || title != null) CenteredTexts(title, hint)
        }
        CenteringSpacer()
    }
}

/** Lo que hay que leer antes de seguir: por qué terminó así la mano o un aviso. Sin [buttonText] se va solo. */
@Composable
internal fun MessagePanel(
    title: String?,
    text: String,
    buttonText: String?,
    isTimed: Boolean,
    clock: TurnClockUi?,
    courtHeight: Dp?,
    onContinueClick: () -> Unit,
) = GamePanel(
    tableHeight = courtHeight,
    minHeight = panelMinHeight(isTimed),
    pinned =
        buttonText?.let {
            { PrimaryButton(text = it, onClick = onContinueClick, modifier = Modifier.fillMaxWidth()) }
        },
) {
    ClockSlot(isTimed, clock)
    CenteredTexts(title, text, Modifier.fillMaxWidth().padding(bottom = PanelGap).heightIn(min = ReasonMinHeight))
    CenteringSpacer()
}

private fun panelMinHeight(isTimed: Boolean): Dp = PanelMinHeight + if (isTimed) TurnClockRoom else 0.dp

/** El lugar del reloj está siempre, aunque no corra el tiempo: lo de abajo no se mueve al tirar. */
@Composable
private fun ClockSlot(
    isTimed: Boolean,
    clock: TurnClockUi?,
) {
    Box(modifier = Modifier.heightIn(min = if (isTimed) TurnClockRoom else 0.dp)) {
        if (clock != null) TurnClockLine(clock)
    }
}

/** [GamePanel] reparte el lugar que sobra: con algo vacío abajo, los textos quedan en el medio. */
@Composable
private fun CenteringSpacer() = Spacer(Modifier)

/** El lector de pantalla los dice cuando cambian. */
@Composable
private fun CenteredTexts(
    title: String?,
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KindButtons(
    kind: BochasThrow,
    isEnabled: Boolean,
    onSelect: (BochasThrow) -> Unit,
) {
    @Composable
    fun Option(
        option: BochasThrow,
        modifier: Modifier = Modifier,
    ) {
        val text = if (option == BochasThrow.ARRIME) Res.string.bochas_arrimar else Res.string.bochas_bochar
        ChoiceButton(
            text = stringResource(text),
            isSelected = option == kind,
            onClick = { onSelect(option) },
            modifier = modifier,
            enabled = isEnabled,
        )
    }

    val options = listOf(BochasThrow.ARRIME, BochasThrow.BOCHAZO)
    val modifier = Modifier.fillMaxWidth().selectableGroup()
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        CallFlow(modifier, gap = PanelGap) { options.forEach { Option(it) } }
    } else {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(PanelGap)) {
            options.forEach { Option(it, Modifier.weight(1f)) }
        }
    }
}
