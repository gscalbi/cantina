package ar.com.cfbc.cantina.composeapp

import androidx.compose.runtime.Composable

/**
 * «Activar avisos»: pide el permiso del sistema o, si el sistema ya no lo muestra, abre los ajustes. [onDone] se llama
 * cuando la persona respondió.
 */
@Composable
internal expect fun rememberActivateNotifications(onDone: () -> Unit): () -> Unit
