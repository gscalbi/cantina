package ar.com.cfbc.cantina.feature.auth.presentation.signin

import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_account_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_account_text
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_games_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_games_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_games_text
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_scores_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_scores_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_scores_text
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_text
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_title
import org.jetbrains.compose.resources.StringResource

/** Para qué se ingresa: lo que dice la pantalla y a dónde vuelve. Sin [back] no vuelve: está en la barra. */
internal enum class SignInPurpose(
    val back: StringResource?,
    val heading: StringResource,
    val text: StringResource,
    val title: StringResource = Res.string.signin_title,
) {
    /** Confirmar el pedido. */
    ORDER(Res.string.signin_back, Res.string.signin_heading, Res.string.signin_text),

    /** Sumar en las tablas del sudoku. */
    SCORES(Res.string.signin_scores_back, Res.string.signin_scores_heading, Res.string.signin_scores_text),

    /** Jugar con otras personas. */
    TABLES(Res.string.signin_games_back, Res.string.signin_games_heading, Res.string.signin_games_text),

    /** El destino Cuenta sin haber ingresado. */
    ACCOUNT(
        back = null,
        Res.string.signin_account_heading,
        Res.string.signin_account_text,
        title = Res.string.account_title,
    ),
}
