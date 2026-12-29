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
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_calls
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_envido_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_envido_ties
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_falta_envido_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_fold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_fold_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_order
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_order_best
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_order_rest
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_real_envido_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_silent
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_ties
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_ties_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_truco_vale_cuatro
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_truco
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val BestCards =
    listOf(
        CardFace.Numbered(1, CardSuit.Swords),
        CardFace.Numbered(1, CardSuit.Clubs),
        CardFace.Numbered(7, CardSuit.Swords),
        CardFace.Numbered(7, CardSuit.Coins),
    )
private val EnvidoCards = listOf(CardFace.Numbered(7, CardSuit.Swords), CardFace.Numbered(6, CardSuit.Swords))

/** Las reglas del truco, en palabras simples. No tiene estado propio. */
@Composable
internal fun TrucoHelpScreen(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val sectionGap = Modifier.padding(top = 16.dp)
    HelpScaffold(onBackClick, orderStrip) {
        HelpTitle(Res.string.help_about)
        HelpText(Res.string.help_truco_about)
        HelpTitle(Res.string.help_truco_order, sectionGap)
        HelpText(Res.string.help_truco_order_best)
        HelpCards(BestCards)
        HelpText(Res.string.help_truco_order_rest)
        HelpTitle(Res.string.help_truco_ties, sectionGap)
        HelpText(Res.string.help_truco_ties_text)
        HelpTitle(Res.string.truco_truco, sectionGap)
        HelpText(Res.string.help_truco_calls)
        HelpList(
            Res.string.help_truco_silent,
            Res.string.help_truco_truco,
            Res.string.help_truco_retruco,
            Res.string.help_truco_vale_cuatro,
        )
        HelpText(Res.string.help_truco_declined)
        HelpTitle(Res.string.truco_envido, sectionGap)
        HelpText(Res.string.help_truco_envido)
        HelpCards(EnvidoCards)
        HelpList(
            Res.string.help_truco_envido_points,
            Res.string.help_truco_real_envido_points,
            Res.string.help_truco_falta_envido_points,
        )
        HelpText(Res.string.help_truco_envido_ties)
        HelpTitle(Res.string.truco_points_flor, sectionGap)
        HelpText(Res.string.help_truco_flor)
        HelpTitle(Res.string.help_truco_fold, sectionGap)
        HelpText(Res.string.help_truco_fold_text)
    }
}

@Composable
private fun HelpList(vararg items: StringResource) {
    items.forEach { HelpItem(mark = "•", text = AnnotatedString(stringResource(it))) }
}

@Preview
@Composable
private fun TrucoHelpPreview() {
    CantinaTheme { TrucoHelpScreen(onBackClick = {}, orderStrip = {}) }
}
