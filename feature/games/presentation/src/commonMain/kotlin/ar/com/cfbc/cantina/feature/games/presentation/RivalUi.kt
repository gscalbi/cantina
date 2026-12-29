package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.core.presentation.UiText

/** Cómo se nombra a quien está enfrente: suelto, adentro de una frase y donde hay poco lugar. */
data class RivalUi(
    val name: UiText,
    val nameInside: UiText = name,
    val shortName: UiText = name,
    /** Debajo del nombre, como el nivel de la máquina. */
    val detail: UiText? = null,
)
