package ar.com.cfbc.cantina.core.designsystem

/** Una opción del selector: su rótulo y su ícono opcional. */
data class SegmentOption(
    val label: String,
    val glyph: Glyph? = null,
)
