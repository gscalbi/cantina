package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_more
import org.jetbrains.compose.resources.stringResource

internal val ScreenPadding = 20.dp

private object GamesScaffoldSpec {
    val HeaderHeight = 68.dp
    val LowHeaderHeight = 56.dp
    val LowTitleMin = 11.sp
}

/**
 * Lo común a todas las pantallas de juegos: el encabezado, la franja del pedido y, si hay, el pie. Sin [onBackClick] es
 * la sala, que está en la barra. Con [isLow] el título se achica hasta entrar en un renglón, para dejarle el alto a la
 * mesa.
 */
@Composable
internal fun GamesScaffold(
    title: String,
    onBackClick: (() -> Unit)?,
    orderStrip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    isLow: Boolean = false,
    headerHeight: Dp = if (isLow) GamesScaffoldSpec.LowHeaderHeight else GamesScaffoldSpec.HeaderHeight,
    onMenuClick: (() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val titleStyle = MaterialTheme.typography.titleLarge
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = headerHeight).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBackClick != null) {
                GlyphButton(Glyph.Back, stringResource(Res.string.games_back), onBackClick)
            }
            Text(
                text = title,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = if (onBackClick == null) 12.dp else 0.dp)
                        .semantics { heading() },
                autoSize =
                    if (isLow) {
                        TextAutoSize.StepBased(
                            GamesScaffoldSpec.LowTitleMin,
                            titleStyle.fontSize,
                        )
                    } else {
                        null
                    },
                maxLines = if (isLow) 1 else Int.MAX_VALUE,
                style = titleStyle,
            )
            if (onMenuClick != null) {
                GlyphButton(Glyph.More, stringResource(Res.string.games_more), onMenuClick)
            }
        }
        orderStrip()
        Column(modifier = Modifier.weight(1f), content = content)
        if (footer != null) GamesFooter(content = footer)
    }
}

/** El pie fijo, con su raya arriba. */
@Composable
internal fun GamesFooter(content: @Composable ColumnScope.() -> Unit) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = ScreenPadding, vertical = if (isLargeText) 8.dp else 14.dp),
            content = content,
        )
    }
}
