@file:Suppress("MagicNumber") // Coordenadas del dibujo de 320 × 200 y segundos de cada escena.

package ar.com.cfbc.cantina

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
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
import androidx.core.graphics.withTranslation
import androidx.lifecycle.lifecycleScope
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.designsystem.OrderSceneIllustration
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

/** Lado del dibujo en píxeles: 80 dp en un teléfono de 400 dpi. */
private const val FRAME_SIZE = 200

private const val QUALITY = 82

/** Hasta qué fracción del radio se ve entero: de ahí al borde se desvanece, para que nada quede cortado. */
private const val SOLID_RADIUS = 0.86f

/**
 * Cómo se recorta [scene] a un círculo de [diameter] unidades y qué tramo se repite: [length] segundos desde [start],
 * lo que dura su movimiento principal. En los últimos [fade] segundos lo demás se funde con el comienzo, para que el
 * bucle no salte. Cada cuadro dura [millis]. [stillAt] es el segundo de la vista chica y de las animaciones apagadas.
 */
private class SceneClip(
    val scene: OrderScene,
    val name: String,
    val center: Offset,
    val diameter: Float,
    val length: Float,
    val stillAt: Float,
    val start: Float = 0f,
    val fade: Float = 0f,
    val millis: Int = 40,
)

private val Clips =
    listOf(
        SceneClip(OrderScene.Received, "received", Offset(160f, 94f), diameter = 312f, length = 6f, stillAt = 3.5f),
        SceneClip(
            scene = OrderScene.Cooking,
            name = "cooking",
            center = Offset(172f, 104f),
            diameter = 300f,
            length = 3.8f,
            stillAt = 0.8f,
            start = 1.9f,
            fade = 0.6f,
        ),
        // Los rayos se repiten cada sexto de vuelta: con cuadros más largos, la rueda parecería girar hacia atrás.
        SceneClip(
            scene = OrderScene.OnTheWay,
            name = "on_the_way",
            center = Offset(149f, 94f),
            diameter = 300f,
            length = 2.48f,
            stillAt = 0f,
            millis = 25,
        ),
        SceneClip(
            scene = OrderScene.ReadyForPickup,
            name = "ready_for_pickup",
            center = Offset(160f, 84f),
            diameter = 264f,
            length = 4.4f,
            stillAt = 2.4f,
        ),
        SceneClip(
            scene = OrderScene.Delivered,
            name = "delivered",
            center = Offset(160f, 92f),
            diameter = 320f,
            length = 4.8f,
            stillAt = 2f,
            start = 2f,
            fade = 0.8f,
        ),
    )

/**
 * Solo en debug: exporta los dibujos de la notificación desde las escenas de la app: de cada una, un WebP animado y su
 * cuadro quieto. La usa `scripts/notification_frames.py`. Pide Android 11 o más nuevo, por el formato en que los guarda.
 */
@RequiresApi(Build.VERSION_CODES.R)
class NotificationFramesActivity : ComponentActivity() {
    private var shown by mutableStateOf<Pair<SceneClip, Float>?>(null)
    private lateinit var view: ComposeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        view = ComposeView(this)
        view.setContent {
            shown?.let { (clip, seconds) ->
                val width = with(LocalDensity.current) { (320 * clip.scale).toDp() }
                Box {
                    OrderSceneIllustration(clip.scene, DishArt.Milanesa, Modifier.width(width), frameAt = seconds)
                }
            }
        }
        setContentView(view)
        lifecycleScope.launch {
            val root = File(filesDir, "notification_frames").apply { deleteRecursively() }
            root.mkdirs()
            for (clip in Clips) {
                File(root, "notification_${clip.name}_still.webp").writeBytes(capture(clip, clip.stillAt).toWebp())
                File(root, "notification_${clip.name}_frames.webp").writeBytes(animatedWebp(frames(clip), FRAME_SIZE))
            }
            File(root, "done").createNewFile()
            finish()
        }
    }

    private suspend fun frames(clip: SceneClip): List<WebpFrame> {
        val frames = mutableListOf<WebpFrame>()
        repeat((clip.length * 1000 / clip.millis).roundToInt()) { index ->
            val elapsed = index * clip.millis / 1000f
            val image = capture(clip, clip.start + elapsed)
            val blend = if (clip.fade == 0f) 0f else 1 - (clip.length - elapsed) / clip.fade
            val mixed =
                if (blend > 0f) mix(image, capture(clip, clip.start + elapsed - clip.length), blend) else image
            val webp = mixed.toWebp()
            val last = frames.lastOrNull()
            if (last != null && last.webp.contentEquals(webp)) {
                frames[frames.lastIndex] = WebpFrame(webp, last.millis + clip.millis)
            } else {
                frames += WebpFrame(webp, clip.millis)
            }
        }
        return frames
    }

    private suspend fun capture(
        clip: SceneClip,
        seconds: Float,
    ): Bitmap {
        shown = clip to seconds
        repeat(3) { awaitFrame() }
        val bitmap = createBitmap(FRAME_SIZE, FRAME_SIZE)
        val radius = FRAME_SIZE / 2f
        val canvas = Canvas(bitmap)
        canvas.withTranslation(radius - clip.center.x * clip.scale, radius - clip.center.y * clip.scale) {
            view.draw(this)
        }
        val edge =
            Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader =
                    RadialGradient(
                        radius,
                        radius,
                        radius,
                        intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                        floatArrayOf(0f, SOLID_RADIUS, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawPaint(edge)
        return bitmap
    }
}

/** De [from] a [to], según [progress] de 0 a 1. */
private fun mix(
    from: Bitmap,
    to: Bitmap,
    progress: Float,
): Bitmap {
    val mixed = createBitmap(from.width, from.height)
    val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    val canvas = Canvas(mixed)
    paint.alpha = ((1 - progress) * 255).roundToInt()
    canvas.drawBitmap(from, 0f, 0f, paint)
    paint.alpha = 255 - paint.alpha
    canvas.drawBitmap(to, 0f, 0f, paint)
    return mixed
}

@RequiresApi(Build.VERSION_CODES.R)
private fun Bitmap.toWebp(): ByteArray =
    ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.WEBP_LOSSY, QUALITY, it) }.toByteArray()

/** Píxeles por unidad de la escena. */
private val SceneClip.scale get() = FRAME_SIZE / diameter
