package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable

/** MOD-5: abre el menú de compartir del teléfono con un texto. */
@Composable
internal expect fun rememberShareText(): (String) -> Unit
