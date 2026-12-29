package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_more
import org.jetbrains.compose.resources.stringResource

internal val ScreenPadding = 20.dp

/** Lo común a todas las pantallas de juegos: el encabezado, la franja del pedido y, si hay, el pie. */
@Composable
internal fun GamesScaffold(
    title: String,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    headerHeight: Dp = 68.dp,
    onMenuClick: (() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = headerHeight).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(Glyph.Back, contentDescription = stringResource(Res.string.games_back), onClick = onBackClick)
            Text(
                text = title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            if (onMenuClick != null) {
                GlyphButton(Glyph.More, stringResource(Res.string.games_more), onMenuClick)
            }
        }
        orderStrip()
        Column(modifier = Modifier.weight(1f), content = content)
        if (footer != null) {
            val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = ScreenPadding, vertical = if (isLargeText) 8.dp else 14.dp),
                content = footer,
            )
        }
    }
}
