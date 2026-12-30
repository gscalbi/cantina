package ar.com.cfbc.cantina.feature.games.presentation.help

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_button
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_draw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_joker
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_joker_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_melds
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_points_all
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_points_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_points_joker
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_points_loose
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_run
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_same
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_throw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_chinchon_turn
import org.jetbrains.compose.resources.stringResource

private val SameNumber =
    listOf(CardSuit.Cups, CardSuit.Swords, CardSuit.Clubs).map { CardFace.Numbered(11, it) }
private val Run = (4..6).map { CardFace.Numbered(it, CardSuit.Coins) }

/** Las reglas del chinchón, en palabras simples. No tiene estado propio. */
@Composable
internal fun ChinchonHelpScreen(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val sectionGap = Modifier.padding(top = 16.dp)
    HelpScaffold(onBackClick, orderStrip) {
        HelpTitle(Res.string.help_about)
        HelpText(Res.string.help_chinchon_about)
        HelpTitle(Res.string.help_chinchon_melds, sectionGap)
        HelpText(Res.string.help_chinchon_same)
        HelpCards(SameNumber)
        HelpText(Res.string.help_chinchon_run)
        HelpCards(Run)
        HelpTitle(Res.string.help_chinchon_turn, sectionGap)
        HelpItem(mark = "1.", text = AnnotatedString(stringResource(Res.string.help_chinchon_draw)))
        HelpItem(mark = "2.", text = AnnotatedString(stringResource(Res.string.help_chinchon_throw)))
        HelpTitle(Res.string.chinchon_cut_button, sectionGap)
        HelpText(Res.string.help_chinchon_cut)
        HelpTitle(Res.string.help_chinchon_points, sectionGap)
        HelpList(
            Res.string.help_chinchon_points_loose,
            Res.string.help_chinchon_points_joker,
            Res.string.help_chinchon_points_all,
            Res.string.help_chinchon_points_chinchon,
        )
        HelpTitle(Res.string.help_chinchon_joker, sectionGap)
        HelpCards(listOf(CardFace.Joker))
        HelpText(Res.string.help_chinchon_joker_text)
    }
}

@Preview
@Composable
private fun ChinchonHelpPreview() {
    CantinaTheme { ChinchonHelpScreen(onBackClick = {}, orderStrip = {}) }
}
