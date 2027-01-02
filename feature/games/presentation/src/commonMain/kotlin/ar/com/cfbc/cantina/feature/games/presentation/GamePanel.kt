package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallButton
import ar.com.cfbc.cantina.core.designsystem.CallFlow
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.SideInset
import kotlin.math.roundToInt

private object GamePanelSpec {
    const val MAX_HEIGHT = 0.64f
    const val SMALL_FROM = 3

    /** En una pantalla muy baja, el texto y un botón que se pueda tocar. */
    val MinRoom = 126.dp
    val Fade = 28.dp
}

/** Entre los textos y los botones de la zona de abajo, y entre un botón y otro. */
internal val PanelGap = 10.dp

private val PanelMargin = 20.dp

/**
 * La zona de abajo de una mesa. Le deja a la mesa por lo menos [tableHeight]; si no entra todo, [content] se desplaza y
 * [pinned] queda siempre a la vista. Al costado de la mesa [tableHeight] es `null`.
 */
@Composable
internal fun GamePanel(
    tableHeight: Dp?,
    minHeight: Dp,
    pinned: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().leaving(tableHeight).heightIn(min = minHeight),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val scroll = rememberScrollState()
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = if (pinned != null) 0.dp else minHeight)
                    .fadeWhileMore(scroll)
                    .verticalScroll(scroll),
            verticalArrangement = Arrangement.SpaceBetween,
            content = content,
        )
        pinned?.invoke()
    }
}

/** La zona de abajo, al lado de la mesa con el teléfono acostado. */
@Composable
internal fun PanelBeside(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.padding(PanelMargin).padding(end = SideInset)) { content() }
}

private fun Modifier.leaving(tableHeight: Dp?): Modifier =
    layout { measurable, constraints ->
        val available = constraints.maxHeight
        val maxHeight =
            if (tableHeight == null) {
                available
            } else {
                minOf((available * GamePanelSpec.MAX_HEIGHT).roundToInt(), available - tableHeight.roundToPx())
                    .coerceAtLeast(minOf(available, GamePanelSpec.MinRoom.roundToPx()))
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
            val top = size.height - GamePanelSpec.Fade.toPx()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, surface), startY = top), Offset(0f, top))
        }
    }
}

/**
 * Qué pasa en la mesa. El lector de pantalla lo dice cada vez que cambia, con [spokenFirst] adelante. En [text], lo que
 * va entre asteriscos se resalta.
 */
@Composable
internal fun PanelTexts(
    title: String?,
    text: String?,
    spokenFirst: String? = null,
) {
    val spoken = listOfNotNull(spokenFirst, title, text?.replace("*", "")).joinToString(". ")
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
internal fun String.withHighlights(): AnnotatedString =
    buildAnnotatedString {
        split('*').forEachIndexed { index, part ->
            if (index % 2 == 0) append(part) else withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) }
        }
    }

internal data class PanelButton(
    val text: String,
    val style: CallStyle,
    val isEnabled: Boolean,
    val onClick: () -> Unit,
)

/** Un renglón de botones. Con letra grande, los que no entran bajan. */
@Composable
internal fun PanelButtonRow(buttons: List<PanelButton>) {
    val isSmall = buttons.size >= GamePanelSpec.SMALL_FROM

    @Composable
    fun Button(
        button: PanelButton,
        modifier: Modifier,
    ) = CallButton(button.text, button.style, button.onClick, modifier, button.isEnabled, isSmall)

    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        CallFlow(gap = PanelGap) {
            // De a tres, los dos más cortos van juntos: así se ocupan dos renglones y no tres.
            val ordered = if (isSmall) buttons.sortedBy { it.text.length } else buttons
            ordered.forEach { Button(it, Modifier) }
        }
    } else {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(PanelGap),
        ) {
            buttons.forEach { Button(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}
