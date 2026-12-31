package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.SaverScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val SECOND = 1_000_000_000L

@OptIn(ExperimentalCoroutinesApi::class)
class CourtPlaybackTest {
    private val game =
        BochasGame.start(BochasRules(), BochasPlayer.ONE).let {
            val played =
                listOf(
                    PlayedBocha(BochasPlayer.TWO, Spot(1.9, 11.0)),
                    PlayedBocha(BochasPlayer.ONE, Spot(3.3, 9.0)),
                )
            it.copy(hand = it.hand.copy(bochin = Spot(2.0, 11.6), played = played))
        }
    private val held = CourtPiece(BochasPlayer.ONE, BochasCourt.HAND)
    private val roll = BochasMove(BochasThrow.ARRIME, aim = 0, power = 700)
    private val flight = BochasMove(BochasThrow.BOCHAZO, aim = 0, power = 600)

    private fun shown(camera: Float = CourtCamera.THROWING) = CourtPlayback(camera).apply { show(game.hand, held) }

    /** Corre [action] con una pantalla de [hertz] y devuelve cuántos segundos duró. */
    private fun TestScope.film(
        hertz: Int,
        onFrame: () -> Unit = {},
        action: suspend () -> Unit,
    ): Double {
        val clock = BroadcastFrameClock()
        val job = launch(clock) { action() }
        runCurrent()
        var frames = 0
        while (job.isActive) {
            clock.sendFrame(frames * SECOND / hertz)
            runCurrent()
            onFrame()
            frames++
            check(frames < hertz * 60) { "No termina" }
        }
        return (frames - 1).toDouble() / hertz
    }

    private fun after(move: BochasMove): BochasGame =
        assertIs<Result.Success<BochasGame>>(game.play(BochasPlayer.ONE, move)).data

    @Test
    fun itEndsWhereTheGameSaysOnAnyScreen() =
        runTest {
            for (move in listOf(roll, flight)) {
                val hand = after(move).hand
                for (hertz in listOf(24, 60, 90, 120, 144)) {
                    val playback = shown()
                    film(hertz) { playback.play(game.roll(move), reducedMotion = false) }
                    assertEquals(hand.toCourtPieces().map { it.spot }, playback.pieces.map { it.spot }, "$hertz, $move")
                }
            }
        }

    @Test
    fun itLastsTheSameOnAnyScreen() =
        runTest {
            val seconds =
                listOf(30, 60, 90, 120).map { hertz ->
                    val playback = shown()
                    film(hertz) { playback.play(game.roll(roll), reducedMotion = false) }
                }
            assertTrue(seconds.max() - seconds.min() < 0.1, "$seconds")
        }

    @Test
    fun theBallMovesInEveryFrameEvenIfTheyDoNotMatchTheSteps() =
        runTest {
            val playback = shown()
            val places = mutableListOf<Double>()
            film(hertz = 100, onFrame = {
                places +=
                    playback.pieces
                        .last()
                        .spot.y
            }) {
                playback.play(game.roll(roll), reducedMotion = false)
            }
            // Al principio, antes de chocar, avanza parejo.
            val advances = places.drop(2).take(30).zipWithNext { from, to -> to - from }
            assertTrue(advances.min() > advances.max() * 0.85, "$advances")
        }

    @Test
    fun theBallToThrowIsSeenFromTheFirstFrame() =
        runTest {
            val playback = CourtPlayback().apply { show(game.hand) }
            val clock = BroadcastFrameClock()
            val job = launch(clock) { playback.play(game.roll(roll), reducedMotion = false) }
            runCurrent()
            assertEquals(BochasCourt.HAND, playback.pieces.last().spot)
            job.cancel()
        }

    @Test
    fun theCameraFollowsWithoutJumps() =
        runTest {
            val playback = shown()
            val cameras = mutableListOf(playback.camera)
            film(hertz = 60, onFrame = { cameras += playback.camera }) {
                playback.play(game.roll(roll), reducedMotion = false)
            }
            assertTrue(cameras.zipWithNext().all { (from, to) -> to >= from && to - from < 0.05f })
            assertTrue(cameras.last() > 0.9f)
        }

    @Test
    fun theCameraGoesBackAndStops() =
        runTest {
            val playback = shown(camera = CourtCamera.MEASURING)
            val seconds = film(hertz = 60) { playback.moveCamera(CourtCamera.THROWING, reducedMotion = false) }
            assertEquals(CourtCamera.THROWING, playback.camera)
            assertTrue(seconds < 2, "$seconds")
        }

    @Test
    fun afterAPauseItGoesOnFromWhereItWas() =
        runTest {
            val playback = shown()
            val clock = BroadcastFrameClock()
            val job = launch(clock) { playback.play(game.roll(roll), reducedMotion = false) }
            runCurrent()
            for (time in listOf(0L, SECOND / 60, SECOND * 600)) {
                clock.sendFrame(time)
                runCurrent()
            }
            assertTrue(
                playback.pieces
                    .last()
                    .spot.y - BochasCourt.HAND.y < 0.5,
            )
            job.cancel()
        }

    @Test
    fun aThrowSeenByHalvesGoesOnAfterTurningThePhone() =
        runTest {
            val before = shown()
            val clock = BroadcastFrameClock()
            val seenSteps = mutableIntStateOf(0)
            val job = launch(clock) { before.play(game.roll(roll), reducedMotion = false, seenSteps) }
            runCurrent()
            for (frame in 0..60) {
                clock.sendFrame(frame * SECOND / 60)
                runCurrent()
            }
            job.cancel()
            val scope = SaverScope { true }
            val saved = checkNotNull(with(CourtPlayback.Saver) { scope.save(before) })
            val resumed = checkNotNull(CourtPlayback.Saver.restore(saved))

            assertEquals(before.camera, resumed.camera)

            val places = mutableListOf<Double>()
            val seconds =
                film(hertz = 60, onFrame = {
                    places +=
                        resumed.pieces
                            .last()
                            .spot.y
                }) { resumed.play(game.roll(roll), reducedMotion = false, seenSteps) }
            val seen =
                before.pieces
                    .last()
                    .spot.y
            assertTrue(abs(places.first() - seen) < 0.1, "$seen, ${places.first()}")
            assertEquals(after(roll).hand.toCourtPieces().map { it.spot }, resumed.pieces.map { it.spot })
            val whole = film(hertz = 60) { shown().play(game.roll(roll), reducedMotion = false) }
            assertEquals(whole - 1, seconds, absoluteTolerance = 0.1)
        }

    @Test
    fun withReducedMotionItGoesStraightToTheEnd() =
        runTest {
            val playback = shown()
            playback.play(game.roll(roll), reducedMotion = true)
            assertEquals(after(roll).hand.toCourtPieces().map { it.spot }, playback.pieces.map { it.spot })
            assertTrue(playback.camera > 0.9f)
            playback.moveCamera(CourtCamera.THROWING, reducedMotion = true)
            assertEquals(CourtCamera.THROWING, playback.camera)
        }

    @Test
    fun onlyTheBallsThatMovedTurn() =
        runTest {
            val playback = shown()
            val before = playback.pieces
            film(hertz = 60) { playback.play(game.roll(roll), reducedMotion = false) }
            for ((old, new) in before.zip(playback.pieces)) {
                if (old.spot == new.spot) assertSame(old.spin, new.spin) else assertNotSame(old.spin, new.spin)
            }
            assertTrue(before.zip(playback.pieces).any { (old, new) -> old.spot == new.spot })
        }

    @Test
    fun theNextHandKeepsTheSpinOfWhatStayed() =
        runTest {
            val playback = shown()
            film(hertz = 60) { playback.play(game.roll(roll), reducedMotion = false) }
            val rolled = playback.pieces
            playback.show(after(roll).hand)
            assertEquals(rolled.size, playback.pieces.size)
            for ((old, new) in rolled.zip(playback.pieces)) assertSame(old.spin, new.spin)
        }

    @Test
    fun aBochazoIsSeenGoingUpAndComingDown() =
        runTest {
            val playback = shown()
            val heights = mutableListOf<Double>()
            film(hertz = 60, onFrame = { heights += playback.pieces.last().height }) {
                playback.play(game.roll(flight), reducedMotion = false)
            }
            assertTrue(heights.max() > 1)
            assertEquals(0.0, heights.last())
            assertTrue(heights.zipWithNext().all { (from, to) -> abs(to - from) < 0.15 })
        }
}
