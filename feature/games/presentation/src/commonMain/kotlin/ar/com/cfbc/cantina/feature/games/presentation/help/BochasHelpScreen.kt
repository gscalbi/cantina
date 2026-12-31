package ar.com.cfbc.cantina.feature.games.presentation.help

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.BochasScoreArt
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_arrimar
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_bochar
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_arrimar_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_bochar_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_bochin_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_drag
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_drag_aim
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_drag_cancel
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_drag_power
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_drag_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_points_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_throws
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_turn
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_turn_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_void
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_void_back
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_void_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_void_line
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_bochas_void_side

/** Las reglas de las bochas, en palabras simples. No tiene estado propio. */
@Composable
internal fun BochasHelpScreen(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val sectionGap = Modifier.padding(top = 16.dp)
    HelpScaffold(onBackClick, orderStrip) {
        HelpTitle(Res.string.help_about)
        HelpText(Res.string.help_bochas_about)
        HelpTitle(Res.string.help_bochas_bochin, sectionGap)
        HelpText(Res.string.help_bochas_bochin_text)
        HelpTitle(Res.string.help_bochas_turn, sectionGap)
        HelpText(Res.string.help_bochas_turn_text)
        HelpTitle(Res.string.help_bochas_drag, sectionGap)
        HelpText(Res.string.help_bochas_drag_text)
        HelpList(
            Res.string.help_bochas_drag_power,
            Res.string.help_bochas_drag_aim,
            Res.string.help_bochas_drag_cancel,
        )
        HelpTitle(Res.string.help_bochas_throws, sectionGap)
        AidItem(Res.string.bochas_arrimar, Res.string.help_bochas_arrimar_text)
        AidItem(Res.string.bochas_bochar, Res.string.help_bochas_bochar_text)
        HelpTitle(Res.string.help_bochas_points, sectionGap)
        HelpText(Res.string.help_bochas_points_text)
        BochasScoreArt(Modifier.padding(vertical = 6.dp))
        HelpTitle(Res.string.help_bochas_void, sectionGap)
        HelpList(
            Res.string.help_bochas_void_back,
            Res.string.help_bochas_void_line,
            Res.string.help_bochas_void_hand,
        )
        HelpText(Res.string.help_bochas_void_side)
    }
}

@Preview
@Composable
private fun BochasHelpPreview() {
    CantinaTheme { BochasHelpScreen(onBackClick = {}, orderStrip = {}) }
}
