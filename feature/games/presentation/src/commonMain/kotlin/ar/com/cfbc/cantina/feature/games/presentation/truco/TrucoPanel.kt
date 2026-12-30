package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.GamePanel
import ar.com.cfbc.cantina.feature.games.presentation.PanelButton
import ar.com.cfbc.cantina.feature.games.presentation.PanelButtonRow
import ar.com.cfbc.cantina.feature.games.presentation.PanelGap
import ar.com.cfbc.cantina.feature.games.presentation.PanelTexts
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_line
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_mine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_total
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

private object TrucoPanelSpec {
    /** La mesa no cambia de alto entre un canto y otro: las cartas no se mueven de lugar. */
    val MinHeight = 174.dp
    val LargeMinHeight = 250.dp
}

/** Lo que pasa en la mesa y los botones. Un botón solo, como «Siguiente mano», queda siempre a la vista. */
@Composable
internal fun TrucoPanel(
    panel: TrucoPanelUi,
    myScore: Int,
    rivalScore: Int,
    onButtonClick: (TrucoAction) -> Unit,
    tableHeight: Dp? = null,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val rows =
        panel.rows.map { row ->
            row.map { button ->
                PanelButton(
                    text = stringResource(button.text),
                    style = button.style,
                    isEnabled = panel.isEnabled,
                    onClick = { onButtonClick(button.action) },
                )
            }
        }
    val loneButton = rows.flatten().singleOrNull()
    GamePanel(
        tableHeight = tableHeight,
        minHeight = if (isLargeText) TrucoPanelSpec.LargeMinHeight else TrucoPanelSpec.MinHeight,
        pinned = loneButton?.let { { PanelButtonRow(listOf(it)) } },
    ) {
        Column(modifier = Modifier.padding(bottom = PanelGap)) {
            PanelTexts(panel.title?.asString(), panel.text?.asString(), panel.rivalPlayed?.asString())
            if (panel.points.isNotEmpty()) PointsList(panel.points, myScore, rivalScore)
        }
        if (loneButton == null) {
            Column(verticalArrangement = Arrangement.spacedBy(PanelGap)) { rows.forEach { PanelButtonRow(it) } }
        }
    }
}

@Composable
private fun PointsList(
    points: List<TrucoPointsUi>,
    myScore: Int,
    rivalScore: Int,
) {
    val style = MaterialTheme.typography.bodyLarge
    val bold = style.copy(fontWeight = FontWeight.Bold)
    points.forEach { line ->
        HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val name = stringResource(line.label)
            val detail = line.detail?.asString()
            Text(
                text = if (detail == null) name else stringResource(Res.string.truco_points_line, name, detail),
                modifier = Modifier.weight(1f),
                style = style,
            )
            val added = if (line.isMine) Res.string.truco_points_mine else Res.string.truco_points_rival
            Text(text = stringResource(added, line.points), style = bold)
        }
    }
    Text(
        text = stringResource(Res.string.truco_total, myScore, rivalScore),
        modifier = Modifier.padding(top = 10.dp),
        style = bold,
    )
}
