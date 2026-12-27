package ar.com.cfbc.cantina.composeapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private object PermissionMemory {
    const val NAME = "notification_permission"
    const val REQUESTED = "requested"
}

@Composable
internal actual fun rememberActivateNotifications(onDone: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val done by rememberUpdatedState(onDone)
    var couldExplain by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            val memory = context.getSharedPreferences(PermissionMemory.NAME, Context.MODE_PRIVATE)
            val couldExplainNow =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
            // Ya se había pedido y no hay nada que explicar ni antes ni después: Android no mostró el diálogo.
            val wasSilent = !isGranted && !couldExplain && !couldExplainNow
            if (wasSilent && memory.getBoolean(PermissionMemory.REQUESTED, false)) context.openNotificationSettings()
            memory.edit().putBoolean(PermissionMemory.REQUESTED, true).apply()
            done()
        }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            couldExplain =
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Sin permiso que pedir, se apagaron en los ajustes: solo ahí se vuelven a encender.
            context.openNotificationSettings()
            done()
        }
    }
}

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
    )
}
