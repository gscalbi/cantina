package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.util.lerp
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasRoll
import ar.com.cfbc.cantina.feature.games.domain.RollingPiece
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/**
 * Lo que se mueve en la cancha: las bochas y la cámara. La pantalla lo recuerda y arma su [CourtScene] con [pieces] y
 * [camera]. Con movimiento reducido todo va directo al final, como las cartas.
 */
@Stable
internal class CourtPlayback(
    camera: Float = CourtCamera.THROWING,
) {
    var pieces: List<CourtPiece> by mutableStateOf(emptyList())
        private set

    var camera: Float by mutableFloatStateOf(camera)
        private set

    /** Cuánto se vio del tiro que se está mostrando, en pasos de [BochasRoll]. */
    private var seenSteps = 0

    /** Muestra las bochas de [hand], quietas, y [held], la que se está por tirar. Las que ya estaban no cambian. */
    fun show(
        hand: BochasHand,
        held: CourtPiece? = null,
    ) {
        seenSteps = 0
        pieces = (hand.toCourtPieces() + listOfNotNull(held)).map { it.keepingSpinOf(pieces) }
    }

    /**
     * Muestra [roll] con la cámara atrás de la bocha, y vuelve un momento después de que todo quedó quieto. Una bocha
     * anulada sigue a la vista hasta el próximo [show]. Si ya se había visto una parte, sigue desde ahí.
     */
    suspend fun play(
        roll: BochasRoll,
        reducedMotion: Boolean,
    ) {
        repeat(seenSteps) { roll.step() }
        val moving =
            roll.pieces.map { piece ->
                MovingPiece(piece, shown = CourtPiece(piece.player, Spot(piece.x, piece.y)).keepingSpinOf(pieces))
            }
        if (reducedMotion) {
            withContext(Dispatchers.Default) { while (!roll.isOver) roll.step() }
            camera = cameraBehind(roll.thrown)
            pieces = moving.map { it.settled() }
            return
        }
        pieces = moving.map { it.settled() }
        var pending = 0.0
        var still = 0.0
        everyFrame { seconds ->
            pending += seconds
            while (pending >= BochasRoll.STEP_SECONDS && !roll.isOver) {
                moving.forEach { it.keepLast() }
                roll.step()
                seenSteps++
                pending -= BochasRoll.STEP_SECONDS
            }
            if (roll.isOver) {
                pieces = moving.map { it.settled() }
                still += seconds
            } else {
                pieces = moving.map { it.between(pending / BochasRoll.STEP_SECONDS) }
            }
            camera = camera.easedTo(cameraBehind(roll.thrown), seconds)
            still < STILL_SECONDS
        }
    }

    /** Lleva la cámara a [target], por ejemplo de vuelta a [CourtCamera.THROWING] para el tiro siguiente. */
    suspend fun moveCamera(
        target: Float,
        reducedMotion: Boolean,
    ) {
        if (reducedMotion) {
            camera = target
        } else {
            everyFrame { seconds ->
                camera = camera.easedTo(target, seconds)
                camera != target
            }
        }
    }

    private fun cameraBehind(thrown: RollingPiece): Float =
        ((thrown.y - FOLLOW_FROM) / FOLLOW_LENGTH).toFloat().coerceIn(CourtCamera.THROWING, CourtCamera.MEASURING)

    /** Se acerca igual de rápido en una pantalla de 60 cuadros por segundo que en una de 120. */
    private fun Float.easedTo(
        target: Float,
        seconds: Double,
    ): Float =
        lerp(target, this, exp(-CAMERA_SPEED * seconds).toFloat()).takeIf { abs(it - target) > CAMERA_REST } ?: target

    /** Llama a [onFrame] en cada cuadro, con lo que pasó desde el anterior, hasta que devuelve `false`. */
    private suspend fun everyFrame(onFrame: (seconds: Double) -> Boolean) {
        var last = withFrameNanos { it }
        do {
            val goesOn =
                withFrameNanos { now ->
                    val seconds = min((now - last) / NANOS, LONGEST_FRAME)
                    last = now
                    onFrame(seconds)
                }
        } while (goesOn)
    }

    companion object {
        /** Al girar el teléfono la pantalla se arma de nuevo: la cámara y el tiro siguen donde estaban. */
        val Saver =
            listSaver<CourtPlayback, Float>(
                save = { listOf(it.camera, it.seenSteps.toFloat()) },
                restore = { (camera, steps) -> CourtPlayback(camera).apply { seenSteps = steps.toInt() } },
            )

        private const val NANOS = 1e9

        /** Después de una pausa, como al salir de la app, sigue desde donde estaba en vez de pegar un salto. */
        private const val LONGEST_FRAME = 0.05
        private const val STILL_SECONDS = 0.55
        private const val FOLLOW_FROM = 2.0
        private const val FOLLOW_LENGTH = 7.5
        private const val CAMERA_SPEED = 4.35
        private const val CAMERA_REST = 0.001f
    }
}

/**
 * Una pieza de [BochasRoll] con su giro. Entre paso y paso se dibuja en el medio: si no, donde los cuadros no coinciden
 * con los pasos se vería a los tirones.
 */
private class MovingPiece(
    private val piece: RollingPiece,
    private var shown: CourtPiece,
) {
    private var lastX = piece.x
    private var lastY = piece.y
    private var lastHeight = piece.height

    fun keepLast() {
        lastX = piece.x
        lastY = piece.y
        lastHeight = piece.height
    }

    fun between(progress: Double): CourtPiece =
        moveTo(
            spot = Spot(x = lastX + (piece.x - lastX) * progress, y = lastY + (piece.y - lastY) * progress),
            height = lastHeight + (piece.height - lastHeight) * progress,
        )

    fun settled(): CourtPiece = moveTo(Spot(piece.x, piece.y), piece.height)

    private fun moveTo(
        spot: Spot,
        height: Double,
    ): CourtPiece {
        if (spot != shown.spot || height != shown.height) {
            val spin = shown.spin.rolled(spot.x - shown.spot.x, spot.y - shown.spot.y, shown.radius)
            shown = shown.copy(spot = spot, height = height, spin = spin)
        }
        return shown
    }
}
