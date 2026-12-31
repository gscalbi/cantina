package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Composable

/** Una opción del selector: su rótulo, su ícono opcional y lo que va después, como un número. */
data class SegmentOption(
    val label: String,
    val glyph: Glyph? = null,
    val badge: @Composable () -> Unit = {},
)
