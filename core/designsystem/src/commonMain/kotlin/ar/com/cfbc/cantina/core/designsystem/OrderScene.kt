// Una función por escena y un preview por cada una (UI-10). Los números son coordenadas del dibujo de 320 × 200.
@file:Suppress("TooManyFunctions", "MagicNumber")

package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Ease
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_garnish_fries
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_plate
import ar.com.cfbc.cantina.core.designsystem.generated.resources.escudo_cfbc
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_celebration
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_cloche
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_cutlery
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_flame_orange
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_flame_yellow
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_fry
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_moto_body
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_moto_box
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_moto_rear
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_moto_rider
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_moto_spokes
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_pan
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_printer
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_sparkle
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_stamp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_street
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_table
import ar.com.cfbc.cantina.core.designsystem.generated.resources.scene_ticket
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private object SceneSpec {
    const val TICKET_SECONDS = 6f
    const val TICKET_LINE_SECONDS = 0.6f
    const val TICKET_LINE_X = 118f
    const val PAN_SECONDS = 1.9f
    const val FRY_Y = 116f
    const val FRY_SCALE = 0.72f
    const val FLAME_DELAY = 0.17f
    const val FLAME_Y = 184f
    const val STREET_WIDTH = 360f
    const val BUMP_SECONDS = 0.62f
    const val GUST_SECONDS = 0.9f
    const val GUST_COUNT = 3
    const val GUST_DELAY = 0.3f
    const val CLOCHE_SECONDS = 4.4f
    const val SPARKLE_DELAY = 0.3f
    const val SERVE_SECONDS = 0.7f
    const val PAPER_COUNT = 22
    const val PAPER_Y = -12f
    const val STEAM_COUNT = 3
    const val STEAM_DELAY = 0.8f
    const val CELEBRATION_MILLIS = 1600
    const val CELEBRATION_IN_MILLIS = 160
    const val CELEBRATION_OUT_MILLIS = 1280
    const val CELEBRATION_BACKDROP = 0.79f
    const val RING_SECONDS = 0.6f
    const val RINGS = 2
}

/** Las escenas del seguimiento, con el dibujo y el movimiento de design/app/esc.js y esc.css. */
enum class OrderScene {
    /** La comanda sale de la impresora y se sella. */
    Received,

    /** El plato pedido salta en la sartén. */
    Cooking,

    /** La moto lleva el pedido. */
    OnTheWay,

    /** La tapa descubre el plato, para retirar en sede. */
    ReadyForPickup,

    /** El plato servido con papelitos. */
    Delivered,
}

/**
 * Dibujo animado de [scene] en proporción 320 × 200, sin fondo propio. [dish] es el plato pedido; sin él queda el
 * plato vacío. Es decorativo: quien lo usa describe el estado para los lectores de pantalla.
 *
 * @param frameAt para exportar un cuadro suelto: la escena en ese segundo, sin la calle ni el viento, que no
 * se repiten con ella.
 */
@Composable
fun OrderSceneIllustration(
    scene: OrderScene,
    dish: DishArt?,
    modifier: Modifier = Modifier,
    frameAt: Float? = null,
) {
    key(scene) {
        when (scene) {
            OrderScene.Received -> ReceivedScene(modifier, frameAt)
            OrderScene.Cooking -> CookingScene(dish, modifier, frameAt)
            OrderScene.OnTheWay -> OnTheWayScene(modifier, frameAt)
            OrderScene.ReadyForPickup -> ReadyForPickupScene(dish, modifier, frameAt)
            OrderScene.Delivered -> DeliveredScene(dish, modifier, frameAt)
        }
    }
}

// Comanda

private val TicketEasing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
private val TicketLoop =
    Loop(
        SceneSpec.TICKET_SECONDS,
        Key(0f, Pose(y = -150f), TicketEasing),
        Key(0.06f, Pose(y = -104f), TicketEasing),
        Key(0.09f, Pose(y = -104f), TicketEasing),
        Key(0.16f, Pose(y = -50f), TicketEasing),
        Key(0.19f, Pose(y = -50f), TicketEasing),
        Key(0.27f, easing = TicketEasing),
        Key(0.92f, easing = TicketEasing),
        Key(1f, Pose(y = 225f)),
    )
private val StampHidden = Pose(rotation = -30f, scaleX = 2.4f, scaleY = 2.4f, alpha = 0f)
private val StampLoop =
    Loop(
        SceneSpec.TICKET_SECONDS,
        Key(0f, StampHidden),
        Key(0.42f, StampHidden),
        Key(0.48f, Pose(scaleX = 0.86f, scaleY = 0.86f)),
        Key(0.52f),
        Key(1f),
    )
private val StampCenter = Offset(192f, 156f)

private class TicketLine(
    val y: Float,
    val width: Float,
    val color: Color,
    val stroke: Float,
    val startAt: Float,
)

private val TicketLines =
    listOf(
        TicketLine(y = 104f, width = 64f, color = SceneInk, stroke = 7f, startAt = 1.62f),
        TicketLine(y = 119f, width = 86f, color = SceneText, stroke = 5f, startAt = 1.9f),
        TicketLine(y = 134f, width = 50f, color = SceneText, stroke = 5f, startAt = 2.18f),
    )

private val PrinterLight = Offset(78f, 26f)
private val PrinterLightAlphas = listOf(1f, 0.6f, 0.2f, 0.6f)

@Composable
private fun ReceivedScene(
    modifier: Modifier,
    frameAt: Float?,
) {
    val ticket = painterResource(Res.drawable.scene_ticket)
    val crest = painterResource(Res.drawable.escudo_cfbc)
    val stamp = painterResource(Res.drawable.scene_stamp)
    val printer = painterResource(Res.drawable.scene_printer)
    SceneCanvas(stillAt = 4f, modifier = modifier, frameAt = frameAt) { seconds ->
        val floor = if (frameAt == null) 203f else Float.MAX_VALUE
        clipRect(left = 60f, top = 33f, right = 260f, bottom = floor) {
            posed(TicketLoop.at(seconds)) {
                art(ticket, x = 98f, y = 18f)
                art(crest, x = 144f, y = 57f, artSize = Size(32f, 32f))
                TicketLines.forEach { ticketLine(it, seconds.mod(SceneSpec.TICKET_SECONDS)) }
                val stampPose = StampLoop.at(seconds)
                posed(stampPose, StampCenter) { art(stamp, x = 174f, y = 138f, alpha = stampPose.alpha) }
            }
        }
        art(printer, x = 56f, y = 12f)
        val light = (cycle(seconds, period = 0.5f) * PrinterLightAlphas.size).toInt()
        drawCircle(SceneLight, radius = 4f, center = PrinterLight, alpha = PrinterLightAlphas[light])
    }
}

private fun DrawScope.ticketLine(
    line: TicketLine,
    ticketSeconds: Float,
) {
    val written = Ease.transform(((ticketSeconds - line.startAt) / SceneSpec.TICKET_LINE_SECONDS).coerceIn(0f, 1f))
    if (written == 0f) return
    drawLine(
        color = line.color,
        start = Offset(SceneSpec.TICKET_LINE_X, line.y),
        end = Offset(SceneSpec.TICKET_LINE_X + line.width * written, line.y),
        strokeWidth = line.stroke,
        cap = StrokeCap.Round,
    )
}

// Cocina

private val PanEasing = CubicBezierEasing(0.4f, 0f, 0.3f, 1f)
private val PanLoop =
    Loop(
        SceneSpec.PAN_SECONDS,
        Key(0f, easing = PanEasing),
        Key(0.14f, Pose(x = 7.98f, y = -0.56f, rotation = -4f), PanEasing),
        Key(0.26f, Pose(x = -7.94f, y = -0.97f, rotation = 7f), PanEasing),
        Key(0.4f, easing = PanEasing),
        Key(0.74f, easing = PanEasing),
        Key(0.8f, Pose(y = 4f), PanEasing),
        Key(1f),
    )
private val PanPivot = Offset(290f, 112f)

private val TossUp = CubicBezierEasing(0.2f, 0.7f, 0.4f, 1f)
private val TossDown = CubicBezierEasing(0.6f, 0f, 0.8f, 0.4f)
private val FoodLoop =
    Loop(
        SceneSpec.PAN_SECONDS,
        Key(0f),
        Key(0.18f, easing = TossUp),
        Key(0.48f, Pose(y = -62f, rotation = 190f), TossDown),
        Key(0.78f, Pose(rotation = 360f)),
        Key(0.83f, Pose(y = 5f, rotation = 360f, scaleX = 1.05f, scaleY = 0.9f)),
        Key(1f, Pose(rotation = 360f)),
    )
private val FoodPivot = Offset(140f, 102f)

private class Fry(
    val x: Float,
    val tilt: Float,
    val delay: Float,
    drift: Float,
    spin: Float,
) {
    val loop =
        Loop(
            SceneSpec.PAN_SECONDS,
            Key(0f),
            Key(0.17f, easing = TossUp),
            Key(0.45f, Pose(x = drift, y = -52f, rotation = spin), TossDown),
            Key(0.76f),
            Key(1f),
        )
}

private val Fries =
    listOf(
        Fry(x = 102f, tilt = 0f, delay = 0f, drift = -10f, spin = -240f),
        Fry(x = 122f, tilt = 37f, delay = 0.05f, drift = 8f, spin = 200f),
        Fry(x = 158f, tilt = 74f, delay = 0.1f, drift = -6f, spin = -240f),
        Fry(x = 178f, tilt = 111f, delay = 0.15f, drift = 12f, spin = 200f),
        Fry(x = 142f, tilt = 148f, delay = 0.2f, drift = 0f, spin = -240f),
    )

private val FlameXs = listOf(96f, 122f, 148f, 174f)
private val FlameLoop =
    Loop(
        period = 1.04f,
        Key(0f, Pose(scaleY = 0.72f), EaseInOut),
        Key(0.5f, Pose(scaleX = 0.9f, scaleY = 1.12f), EaseInOut),
        Key(1f, Pose(scaleY = 0.72f)),
    )

@Composable
private fun CookingScene(
    dish: DishArt?,
    modifier: Modifier,
    frameAt: Float?,
) {
    val food = dish?.let { painterResource(it.resource) }
    val fry = painterResource(Res.drawable.scene_fry)
    val pan = painterResource(Res.drawable.scene_pan)
    val flames =
        listOf(painterResource(Res.drawable.scene_flame_orange), painterResource(Res.drawable.scene_flame_yellow))
    SceneCanvas(stillAt = 0.8f, modifier = modifier, frameAt = frameAt) { seconds ->
        steam(seconds, x = 140f, y = 52f, scale = 0.9f)
        FlameXs.forEachIndexed { index, x ->
            posed(FlameLoop.at(seconds + index * SceneSpec.FLAME_DELAY), Offset(x, SceneSpec.FLAME_Y)) {
                art(flames[index % flames.size], x = x - 18f, y = 138f)
            }
        }
        drawLine(SceneInk, Offset(66f, 187f), Offset(208f, 187f), strokeWidth = 6f, cap = StrokeCap.Round)
        posed(PanLoop.at(seconds), PanPivot) {
            if (dish.hasFries) Fries.forEach { tossedFry(it, fry, seconds) }
            if (food != null) posed(FoodLoop.at(seconds), FoodPivot) { foodInPan(dish, food) }
            art(pan, x = 60f, y = 98f)
        }
    }
}

private fun DrawScope.foodInPan(
    dish: DishArt,
    food: Painter,
) {
    if (dish == DishArt.Milanesa) {
        art(food, x = 78f, y = 62f, artSize = Size(124f, 80f))
    } else {
        art(food, x = 66f, y = 54f, artSize = Size(148f, 96f))
    }
}

private fun DrawScope.tossedFry(
    fry: Fry,
    painter: Painter,
    seconds: Float,
) {
    posed(fry.loop.at(seconds - fry.delay), Offset(fry.x, SceneSpec.FRY_Y)) {
        posed(
            Pose(
                x = fry.x - 14f,
                y = SceneSpec.FRY_Y,
                rotation = fry.tilt,
                scaleX = SceneSpec.FRY_SCALE,
                scaleY = SceneSpec.FRY_SCALE,
            ),
        ) {
            art(painter, x = -2f, y = -10f)
        }
    }
}

// Moto

private val BikeLoop = bumpLoop(Pose(y = -2.5f))
private val BoxLoop = bumpLoop(Pose(rotation = -1.6f))
private val RiderLoop = bumpLoop(Pose(y = -1.5f, rotation = 0.8f))
private val BoxPivot = Offset(78f, 120f)
private val RiderPivot = Offset(146f, 108f)
private val WheelXs = listOf(92f, 242f)
private val RoadDash = PathEffect.dashPathEffect(floatArrayOf(22f, 18f))

private val WindLoop =
    Loop(
        SceneSpec.GUST_SECONDS,
        Key(0f, Pose(x = 26f, alpha = 0f), LinearEasing),
        Key(0.4f, Pose(x = 5.2f), LinearEasing),
        Key(1f, Pose(x = -26f, alpha = 0f)),
    )
private val ExhaustLoop =
    Loop(
        SceneSpec.GUST_SECONDS,
        Key(0f, Pose(scaleX = 0.3f, scaleY = 0.3f, alpha = 0.9f), LinearEasing),
        Key(1f, Pose(x = -34f, y = -14f, scaleX = 1.3f, scaleY = 1.3f, alpha = 0f)),
    )
private val ExhaustCenter = Offset(42f, 166f)

private fun bumpLoop(top: Pose) =
    Loop(SceneSpec.BUMP_SECONDS, Key(0f, easing = EaseInOut), Key(0.5f, top, EaseInOut), Key(1f))

@Composable
private fun OnTheWayScene(
    modifier: Modifier,
    frameAt: Float?,
) {
    val street = painterResource(Res.drawable.scene_street)
    val box = painterResource(Res.drawable.scene_moto_box)
    val crest = painterResource(Res.drawable.escudo_cfbc)
    val rear = painterResource(Res.drawable.scene_moto_rear)
    val spokes = painterResource(Res.drawable.scene_moto_spokes)
    val body = painterResource(Res.drawable.scene_moto_body)
    val rider = painterResource(Res.drawable.scene_moto_rider)
    SceneCanvas(stillAt = 0.6f, modifier = modifier, frameAt = frameAt) { seconds ->
        if (frameAt == null) {
            road(street, seconds)
            repeat(SceneSpec.GUST_COUNT) { gust(it, seconds + it * SceneSpec.GUST_DELAY) }
        }
        posed(BikeLoop.at(seconds)) {
            posed(BoxLoop.at(seconds), BoxPivot) {
                art(box, x = 32f, y = 42f)
                art(crest, x = 61f, y = 65f, artSize = Size(24f, 24f))
            }
            art(rear, x = 40f, y = 110f)
            val turn = Pose(y = 158f, rotation = cycle(seconds, period = 0.45f) * 360f)
            WheelXs.forEach { x -> translate(left = x) { posed(turn) { art(spokes, x = -13f, y = -13f) } } }
            art(body, x = 56f, y = 58f)
            posed(RiderLoop.at(seconds), RiderPivot) { art(rider, x = 108f, y = 2f) }
        }
    }
}

private fun DrawScope.road(
    street: Painter,
    seconds: Float,
) {
    val scrolled = cycle(seconds, period = 9f) * SceneSpec.STREET_WIDTH
    art(street, x = -scrolled, y = 110f, alpha = 0.62f)
    art(street, x = SceneSpec.STREET_WIDTH - scrolled, y = 110f, alpha = 0.62f)
    drawLine(SceneInk, Offset(0f, 183f), Offset(320f, 183f), strokeWidth = 3f, cap = StrokeCap.Round)
    translate(left = cycle(seconds, period = 0.5f) * -40f) {
        drawLine(
            color = SceneSteam,
            start = Offset(-40f, 193f),
            end = Offset(380f, 193f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
            pathEffect = RoadDash,
        )
    }
}

private fun DrawScope.gust(
    index: Int,
    seconds: Float,
) {
    val wind = WindLoop.at(seconds)
    val start = Offset(2f + index * 5f, 64f + index * 24f)
    posed(wind) {
        val end = start + Offset(20f - index * 4f, 0f)
        drawLine(SceneWind, start, end, strokeWidth = 4f, cap = StrokeCap.Round, alpha = wind.alpha)
    }
    val exhaust = ExhaustLoop.at(seconds)
    posed(exhaust, ExhaustCenter) {
        drawCircle(Color.White, radius = 7f, center = ExhaustCenter, alpha = exhaust.alpha)
        drawCircle(SceneExhaust, radius = 7f, center = ExhaustCenter, alpha = exhaust.alpha, style = Stroke(2f))
    }
}

// Tapa

private val ClochePivot = Offset(160f, 128f)
private val ClocheAway = Pose(x = 80f, y = -250f, rotation = 28f)
private val ClocheLifted = Pose(x = 3f, y = -36f, rotation = 4f)
private val ClocheLoop =
    Loop(
        SceneSpec.CLOCHE_SECONDS,
        Key(0f),
        Key(0.14f),
        Key(0.18f, Pose(y = 2f, rotation = -1f), EaseIn),
        Key(0.26f, ClocheLifted, LinearEasing),
        Key(0.39f, ClocheAway, EaseIn),
        Key(0.76f, ClocheAway, EaseIn),
        Key(0.88f, ClocheLifted, EaseOut),
        Key(0.94f, Pose(y = 1f)),
        Key(0.96f),
        Key(1f),
    )
private val Hidden = Pose(alpha = 0f)
private val RevealLoop =
    Loop(
        SceneSpec.CLOCHE_SECONDS,
        Key(0f, Hidden),
        Key(0.17f, Hidden),
        Key(0.2f),
        Key(0.93f),
        Key(0.96f, Hidden),
        Key(1f, Hidden),
    )
private val GlowLoop =
    Loop(
        SceneSpec.CLOCHE_SECONDS,
        Key(0f, Hidden),
        Key(0.33f, Hidden),
        Key(0.43f),
        Key(0.74f),
        Key(0.81f, Hidden),
        Key(1f, Hidden),
    )

private val SparkleCenters = listOf(Offset(62f, 60f), Offset(258f, 54f), Offset(238f, 112f), Offset(78f, 116f))
private val SparkleSmall = Pose(scaleX = 0.2f, scaleY = 0.2f, alpha = 0f)
private val SparkleLoop =
    Loop(1.5f, Key(0f, SparkleSmall, EaseInOut), Key(0.5f, easing = EaseInOut), Key(1f, SparkleSmall))

@Composable
private fun ReadyForPickupScene(
    dish: DishArt?,
    modifier: Modifier,
    frameAt: Float?,
) {
    val table = painterResource(Res.drawable.scene_table)
    val plate = painterResource(Res.drawable.dish_plate)
    val food = foodPainters(dish)
    val cloche = painterResource(Res.drawable.scene_cloche)
    val sparkle = painterResource(Res.drawable.scene_sparkle)
    SceneCanvas(stillAt = 2.4f, modifier = modifier, frameAt = frameAt) { seconds ->
        art(table, x = 0f, y = 150f)
        art(plate, x = 60f, y = 46f)
        val reveal = RevealLoop.at(seconds).alpha
        food.forEach { art(it, x = 84f, y = 63f, artSize = Size(152f, 121.6f), alpha = reveal) }
        val glow = GlowLoop.at(seconds).alpha
        steam(seconds, x = 160f, y = 62f, scale = 0.7f, alpha = glow)
        posed(ClocheLoop.at(seconds), ClochePivot) { art(cloche, x = 74f, y = 16f) }
        SparkleCenters.forEachIndexed { index, center ->
            val pose = SparkleLoop.at(seconds - index * SceneSpec.SPARKLE_DELAY)
            posed(pose, center) {
                art(sparkle, x = center.x - 11f, y = center.y - 11f, alpha = pose.alpha * glow)
            }
        }
    }
}

// Entregado

private val ServeEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
private val ServeFrom = Pose(y = -46f, scaleX = 0.8f, scaleY = 0.8f, alpha = 0f)
private val ServePivot = Offset(160f, 150f)

@Composable
private fun DeliveredScene(
    dish: DishArt?,
    modifier: Modifier,
    frameAt: Float?,
) {
    val table = painterResource(Res.drawable.scene_table)
    val cutlery = painterResource(Res.drawable.scene_cutlery)
    val plate = painterResource(Res.drawable.dish_plate)
    val food = foodPainters(dish)
    SceneCanvas(stillAt = 2f, modifier = modifier, frameAt = frameAt) { seconds ->
        art(table, x = 0f, y = 150f)
        Confetti.forEach { confetti(it, seconds) }
        val served = ServeEasing.transform((seconds / SceneSpec.SERVE_SECONDS).coerceIn(0f, 1f))
        val pose = lerp(ServeFrom, Pose(), served)
        posed(pose, ServePivot) {
            art(cutlery, x = 31f, y = 66f, alpha = pose.alpha)
            art(plate, x = 60f, y = 34f, alpha = pose.alpha)
            food.forEach { art(it, x = 60f, y = 34f, alpha = pose.alpha) }
        }
        steam(seconds, x = 160f, y = 44f, scale = 0.75f)
    }
}

// Pedido recibido

private val BellPivot = Offset(160f, 140f)
private val BellOutline = Stroke(4f)
private val BellDome =
    Path().apply {
        moveTo(115f, 130f)
        quadraticTo(115f, 65f, 160f, 65f)
        quadraticTo(205f, 65f, 205f, 130f)
        close()
    }
private val RingLoop =
    Loop(
        SceneSpec.RING_SECONDS,
        Key(0f, easing = EaseInOut),
        Key(0.25f, Pose(rotation = -8f), EaseInOut),
        Key(0.75f, Pose(rotation = 8f), EaseInOut),
        Key(1f),
    )

/**
 * La campana con papelitos sobre la pantalla, una vez: avisa [onFinished] al irse. No recibe toques. Con movimiento
 * reducido el dibujo queda quieto el mismo tiempo.
 */
@Composable
fun CelebrationOverlay(
    text: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val visibility = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        if (reducedMotion) {
            delay(SceneSpec.CELEBRATION_MILLIS.toLong())
        } else {
            visibility.animateTo(
                targetValue = 0f,
                animationSpec =
                    keyframes {
                        durationMillis = SceneSpec.CELEBRATION_MILLIS
                        1f at SceneSpec.CELEBRATION_IN_MILLIS
                        1f at SceneSpec.CELEBRATION_OUT_MILLIS
                    },
            )
        }
        finish()
    }
    Column(
        modifier =
            modifier
                .graphicsLayer { alpha = visibility.value }
                .background(MaterialTheme.colorScheme.background.copy(alpha = SceneSpec.CELEBRATION_BACKDROP)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SceneCanvas(stillAt = 0f, modifier = Modifier.width(230.dp)) { seconds ->
            Confetti.forEach { confetti(it, seconds) }
            val ringing = seconds < SceneSpec.RING_SECONDS * SceneSpec.RINGS
            posed(if (ringing) RingLoop.at(seconds) else Pose(), BellPivot) { bell() }
        }
        Text(text = text, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
    }
}

private fun DrawScope.bell() {
    drawPath(BellDome, SceneSky)
    drawPath(BellDome, SceneInk, style = BellOutline)
    val corner = Offset(105f, 130f)
    val base = Size(110f, 12f)
    drawRect(SceneBell, corner, base)
    drawRect(SceneInk, corner, base, style = BellOutline)
}

private class Paper(
    val x: Float,
    val size: Size,
    val color: Color,
    val delay: Float,
    val period: Float,
)

private val PaperColors = listOf(Color.White, SceneSky, ScenePale, SceneGold)
private val PaperCorner = CornerRadius(1.5f)
private val PaperOutline = Stroke(1.2f)
private val PaperEnd = Pose(x = 14f, y = 226f, rotation = 560f)
private val Confetti =
    List(SceneSpec.PAPER_COUNT) { i ->
        Paper(
            x = (i * 47) % 310 + 5f,
            size = Size(6f + i % 3 * 2, 9f + i % 4 * 2),
            color = PaperColors[i % PaperColors.size],
            delay = (i * 0.37f) % 3.4f,
            period = 2.6f + i % 5 * 0.35f,
        )
    }

private fun DrawScope.confetti(
    paper: Paper,
    seconds: Float,
) {
    val corner = Offset(paper.x, SceneSpec.PAPER_Y)
    posed(lerp(Pose(), PaperEnd, cycle(seconds + paper.delay, paper.period)), corner) {
        drawRoundRect(paper.color, corner, paper.size, PaperCorner)
        drawRoundRect(SceneInk, corner, paper.size, PaperCorner, style = PaperOutline)
    }
}

// Piezas compartidas

/** En las escenas, estos platos van con papas fritas, como en el diseño. */
private val DishArt?.hasFries
    get() = this == DishArt.Milanesa || this == DishArt.Pollo || this == DishArt.BifeACaballo

/** Lo que va sobre el plato, de atrás hacia adelante. */
@Composable
private fun foodPainters(dish: DishArt?): List<Painter> =
    listOfNotNull(
        if (dish.hasFries) painterResource(Res.drawable.dish_garnish_fries) else null,
        dish?.let { painterResource(it.resource) },
    )

private val SteamStroke = Stroke(width = 6f, cap = StrokeCap.Round)
private val SteamLoop =
    Loop(
        period = 2.4f,
        Key(0f, Pose(y = 14f, alpha = 0f), LinearEasing),
        Key(0.35f, Pose(y = 3.5f, alpha = 0.9f), LinearEasing),
        Key(1f, Pose(y = -16f, alpha = 0f)),
    )
private val SteamPath =
    Path().apply {
        relativeQuadraticTo(-9f, -11f, 0f, -22f)
        relativeQuadraticTo(9f, -11f, 0f, -22f)
    }

private fun DrawScope.steam(
    seconds: Float,
    x: Float,
    y: Float,
    scale: Float,
    alpha: Float = 1f,
) {
    translate(x, y) {
        scale(scale, pivot = Offset.Zero) {
            repeat(SceneSpec.STEAM_COUNT) { index ->
                val pose = SteamLoop.at(seconds + index * SceneSpec.STEAM_DELAY)
                translate(left = (index - 1) * 22f, top = pose.y) {
                    drawPath(SteamPath, SceneSteam, alpha = pose.alpha * alpha, style = SteamStroke)
                }
            }
        }
    }
}

@Preview
@Composable
private fun ReceivedScenePreview() = ScenePreview(OrderScene.Received)

@Preview
@Composable
private fun CookingScenePreview() = ScenePreview(OrderScene.Cooking)

@Preview
@Composable
private fun OnTheWayScenePreview() = ScenePreview(OrderScene.OnTheWay)

@Preview
@Composable
private fun ReadyForPickupScenePreview() = ScenePreview(OrderScene.ReadyForPickup)

@Preview
@Composable
private fun DeliveredScenePreview() = ScenePreview(OrderScene.Delivered)

@Composable
private fun ScenePreview(scene: OrderScene) {
    CantinaTheme {
        OrderSceneIllustration(scene = scene, dish = DishArt.Milanesa, modifier = Modifier.width(320.dp))
    }
}

@Preview
@Composable
private fun CelebrationOverlayPreview() {
    CantinaTheme {
        CelebrationOverlay(
            text = stringResource(Res.string.sample_celebration),
            onFinished = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
