package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.Modifier

/** MOD-5: arrastrar desde el borde mueve la carta, no vuelve atrás como hace el gesto de Android. iOS no lo permite. */
expect fun Modifier.withoutBackSwipe(): Modifier
