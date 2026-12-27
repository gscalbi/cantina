package ar.com.cfbc.cantina.composeapp

import androidx.compose.runtime.Composable

/** En iOS no hay avisos: las pantallas que lo ofrecen no aparecen. */
@Composable
internal actual fun rememberActivateNotifications(onDone: () -> Unit): () -> Unit = onDone
