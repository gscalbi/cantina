package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallButton
import ar.com.cfbc.cantina.core.designsystem.CallFlow
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_line
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_mine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_total
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private object TrucoPanelSpec {
    const val MAX_HEIGHT = 0.64f
    const val SMALL_FROM = 3

    /** La mesa no cambia de alto entre un canto y otro: las cartas no se mueven de lugar. */
    val MinHeight = 174.dp
    val LargeMinHeight = 250.dp
    val Gap = 10.dp

    /** En una pantalla muy baja, el texto y un botón que se pueda tocar. */
    val MinRoom = 126.dp
    val Fade = 28.dp
}

/**
 * Lo que pasa en la mesa y los botones. Le deja a la mesa por lo menos [tableHeight]; si no entra todo, se desplaza, y
 * un botón solo, como «Siguiente mano», queda siempre a la vista. Al costado de la mesa [tableHeight] es `null`.
 */
@Composable
internal fun TrucoPanel(
    panel: TrucoPanelUi,
    myScore: Int,
    rivalScore: Int,
    onButtonClick: (TrucoAction) -> Unit,
    tableHeight: Dp? = null,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val isLoneButton = panel.rows.sumOf { it.size } == 1
    val minHeight = if (isLargeText) TrucoPanelSpec.LargeMinHeight else TrucoPanelSpec.MinHeight

    @Composable
    fun Rows() =
        Column(verticalArrangement = Arrangement.spacedBy(TrucoPanelSpec.Gap)) {
            panel.rows.forEach { row -> ButtonRow(row, panel.isEnabled, isLargeText, onButtonClick) }
        }
    Column(
        modifier = Modifier.fillMaxWidth().leaving(tableHeight).heightIn(min = minHeight),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val scroll = rememberScrollState()
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = if (isLoneButton) 0.dp else minHeight)
                    .fadeWhileMore(scroll)
                    .verticalScroll(scroll),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.padding(bottom = TrucoPanelSpec.Gap)) {
                PanelTexts(panel)
                if (panel.points.isNotEmpty()) PointsList(panel.points, myScore, rivalScore)
            }
            if (!isLoneButton) Rows()
        }
        if (isLoneButton) Rows()
    }
}

private fun Modifier.leaving(tableHeight: Dp?): Modifier =
    layout { measurable, constraints ->
        val available = constraints.maxHeight
        val maxHeight =
            if (tableHeight == null) {
                available
            } else {
                minOf((available * TrucoPanelSpec.MAX_HEIGHT).roundToInt(), available - tableHeight.roundToPx())
                    .coerceAtLeast(minOf(available, TrucoPanelSpec.MinRoom.roundToPx()))
            }
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = maxHeight))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** Apaga el borde de abajo mientras quede algo por ver: un corte justo entre dos botones no lo diría. */
@Composable
private fun Modifier.fadeWhileMore(scroll: ScrollState): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    return drawWithContent {
        drawContent()
        if (scroll.canScrollForward) {
            val top = size.height - TrucoPanelSpec.Fade.toPx()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, surface), startY = top), Offset(0f, top))
        }
    }
}

@Composable
private fun PanelTexts(panel: TrucoPanelUi) {
    val title = panel.title?.asString()
    val text = panel.text?.asString()
    val spoken = listOfNotNull(panel.rivalPlayed?.asString(), title, text?.replace("*", "")).joinToString(". ")
    Column(
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (title != null) Text(text = title, style = MaterialTheme.typography.headlineMedium)
        if (text != null) Text(text = text.withHighlights(), style = MaterialTheme.typography.bodyLarge)
    }
}

/** En negrita lo que va entre asteriscos. */
private fun String.withHighlights(): AnnotatedString =
    buildAnnotatedString {
        split('*').forEachIndexed { index, part ->
            if (index % 2 == 0) append(part) else withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) }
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

@Composable
private fun ButtonRow(
    buttons: List<TrucoButtonUi>,
    isEnabled: Boolean,
    isLargeText: Boolean,
    onClick: (TrucoAction) -> Unit,
) {
    val isSmall = buttons.size >= TrucoPanelSpec.SMALL_FROM

    @Composable
    fun Button(
        button: TrucoButtonUi,
        text: String,
        modifier: Modifier,
    ) = CallButton(text, button.style, onClick = { onClick(button.action) }, modifier, isEnabled, isSmall)

    val texts = buttons.map { stringResource(it.text) }
    if (isLargeText) {
        CallFlow(gap = TrucoPanelSpec.Gap) {
            // De a tres, los dos más cortos van juntos: así se ocupan dos renglones y no tres.
            val ordered = buttons.zip(texts).let { all -> if (isSmall) all.sortedBy { it.second.length } else all }
            ordered.forEach { (button, text) -> Button(button, text, Modifier) }
        }
    } else {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(TrucoPanelSpec.Gap),
        ) {
            buttons.zip(texts).forEach { (button, text) -> Button(button, text, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}
