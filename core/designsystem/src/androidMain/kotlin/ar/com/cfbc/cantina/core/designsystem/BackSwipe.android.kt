package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier

actual fun Modifier.withoutBackSwipe(): Modifier = systemGestureExclusion()
