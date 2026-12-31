package ar.com.cfbc.cantina.core.designsystem

/** Una opción del selector: su rótulo y, si lleva, un ícono adelante o cuántos hay detrás. */
data class SegmentOption(
    val label: String,
    val glyph: Glyph? = null,
    val count: SegmentCount? = null,
)

/** [description] es lo que dice el lector de pantalla en vez del número suelto. */
data class SegmentCount(
    val value: Int,
    val description: String,
)
