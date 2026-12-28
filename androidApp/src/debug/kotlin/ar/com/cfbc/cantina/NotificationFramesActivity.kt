@file:Suppress("MagicNumber") // Coordenadas del dibujo de 320 × 200 y segundos de cada escena.

package ar.com.cfbc.cantina

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.lifecycle.lifecycleScope
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.designsystem.OrderSceneIllustration
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import java.io.File

/** Lado de cada cuadro en píxeles: 147 KB en memoria. Con 28 cuadros son 4,1 MB, y Android admite 5 por aviso. */
private const val FRAME_SIZE = 192

/**
 * Cómo se recorta [scene] a un círculo de [diameter] unidades y en qué segundos se la mira. [still] es el cuadro de la
 * vista chica y de las animaciones apagadas.
 */
private class SceneFrames(
    val scene: OrderScene,
    val name: String,
    val center: Offset,
    val diameter: Float,
    val seconds: List<Float>,
    val millis: Int,
    val still: Int,
)

private fun every(
    step: Float,
    from: Float,
    count: Int,
) = List(count) { from + it * step }

private val Scenes =
    listOf(
        // Entre el sello y la salida de la comanda no pasa nada: esos segundos se saltean.
        SceneFrames(
            scene = OrderScene.Received,
            name = "received",
            center = Offset(160f, 104f),
            diameter = 270f,
            seconds = every(0.15f, from = 0f, count = 22) + every(0.15f, from = 5.1f, count = 6),
            millis = 150,
            still = 21,
        ),
        SceneFrames(
            scene = OrderScene.Cooking,
            name = "cooking",
            center = Offset(178f, 100f),
            diameter = 292f,
            seconds = every(0.1f, from = 0f, count = 19),
            millis = 100,
            still = 8,
        ),
        SceneFrames(
            scene = OrderScene.OnTheWay,
            name = "on_the_way",
            center = Offset(149f, 94f),
            diameter = 281f,
            seconds = every(0.0775f, from = 0f, count = 8),
            millis = 78,
            still = 0,
        ),
        SceneFrames(
            scene = OrderScene.ReadyForPickup,
            name = "ready_for_pickup",
            center = Offset(160f, 85f),
            diameter = 230f,
            seconds = every(0.143f, from = 0.4f, count = 28),
            millis = 143,
            still = 14,
        ),
        SceneFrames(
            scene = OrderScene.Delivered,
            name = "delivered",
            center = Offset(160f, 70f),
            diameter = 264f,
            seconds = every(0.125f, from = 0.25f, count = 24),
            millis = 125,
            still = 14,
        ),
    )

/**
 * Solo en debug: exporta los cuadros de la notificación desde las escenas de la app, como recursos de Android. La usa
 * `scripts/notification_frames.py`. Pide Android 11 o más nuevo, por el formato en que los guarda.
 */
@RequiresApi(Build.VERSION_CODES.R)
class NotificationFramesActivity : ComponentActivity() {
    private var shown by mutableStateOf<Pair<SceneFrames, Float>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = ComposeView(this)
        view.setContent {
            shown?.let { (frames, seconds) ->
                val width = with(LocalDensity.current) { (320 * frames.scale).toDp() }
                Box {
                    OrderSceneIllustration(frames.scene, DishArt.Milanesa, Modifier.width(width), frameAt = seconds)
                }
            }
        }
        setContentView(view)
        lifecycleScope.launch {
            val root = File(filesDir, "notification_frames").apply { deleteRecursively() }
            val drawables = File(root, "drawable-nodpi").apply { mkdirs() }
            for (frames in Scenes) {
                frames.seconds.forEachIndexed { index, seconds ->
                    shown = frames to seconds
                    repeat(3) { awaitFrame() }
                    File(drawables, frames.fileName(index) + ".webp").outputStream().use {
                        view.capture(frames).compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it)
                    }
                }
            }
            File(root, "values").mkdirs()
            File(root, "values/notification_frames.xml").writeText(resources())
            File(root, "done").createNewFile()
            finish()
        }
    }

    private fun ComposeView.capture(frames: SceneFrames): Bitmap {
        val bitmap = createBitmap(FRAME_SIZE, FRAME_SIZE)
        val radius = FRAME_SIZE / 2f
        val circle = Path().apply { addCircle(radius, radius, radius, Path.Direction.CW) }
        Canvas(bitmap).withClip(circle) {
            translate(radius - frames.center.x * frames.scale, radius - frames.center.y * frames.scale)
            draw(this)
        }
        return bitmap
    }

    private fun resources() =
        buildString {
            appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            appendLine("<!-- Generado por scripts/notification_frames.py. No se edita a mano. -->")
            appendLine("<resources>")
            for (frames in Scenes) {
                val still = "@drawable/${frames.fileName(frames.still)}"
                appendLine("""    <item name="notification_${frames.name}_still" type="drawable">$still</item>""")
                appendLine("""    <integer name="notification_${frames.name}_millis">${frames.millis}</integer>""")
                appendLine("""    <array name="notification_${frames.name}_frames">""")
                for (index in frames.seconds.indices) {
                    appendLine("        <item>@drawable/${frames.fileName(index)}</item>")
                }
                appendLine("    </array>")
            }
            appendLine("</resources>")
        }
}

/** Píxeles por unidad de la escena. */
private val SceneFrames.scale get() = FRAME_SIZE / diameter

private fun SceneFrames.fileName(index: Int) = "notification_${name}_${index.toString().padStart(2, '0')}"
