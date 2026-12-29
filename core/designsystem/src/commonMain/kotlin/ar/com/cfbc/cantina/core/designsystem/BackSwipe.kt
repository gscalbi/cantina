package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.Modifier

/** MOD-5: arrastrar algo que está contra el borde no vuelve atrás, como haría el gesto de Android. iOS no lo permite. */
expect fun Modifier.withoutBackSwipe(): Modifier
