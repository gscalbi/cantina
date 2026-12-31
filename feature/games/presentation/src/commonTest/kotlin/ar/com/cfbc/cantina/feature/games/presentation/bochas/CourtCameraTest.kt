package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val RADIUS = BochasCourt.BOCHA_RADIUS.toFloat()

class CourtCameraTest {
    private val sizes =
        listOf(320f to 400f, 390f to 560f, 390f to 634f, 840f to 1100f, 1200f to 700f, 800f to 360f, 1170f to 1902f)
    private val views = listOf(CourtCamera.THROWING, 0.3f, 0.5f, 0.8f, CourtCamera.MEASURING)

    private fun everyCamera(check: (camera: CourtCamera) -> Unit) {
        for ((width, height) in sizes) {
            for (progress in views) check(CourtCamera(width, height, progress))
        }
    }

    @Test
    fun fartherLooksSmallerAndHigher() {
        everyCamera { camera ->
            val spots = listOf(8f, 10f, 12f, 15f, 27f)
            for ((near, far) in spots.zipWithNext()) {
                assertTrue(camera.scaleAt(far) < camera.scaleAt(near), "$camera")
                assertTrue(camera.project(2f, far).y < camera.project(2f, near).y, "$camera")
            }
            assertTrue(camera.horizon < camera.project(2f, 27f).y, "$camera")
        }
    }

    @Test
    fun whatIsInTheAirIsDrawnAboveItsSpot() {
        everyCamera { camera ->
            assertTrue(camera.project(1f, 10f, z = 1f).y < camera.project(1f, 10f).y, "$camera")
        }
    }

    @Test
    fun theCourtIsCenteredAndItsSidesAreEven() {
        everyCamera { camera ->
            assertEquals(camera.width / 2, camera.project(2f, 10f).x, absoluteTolerance = 0.01f)
            val left = camera.project(0f, 10f).x
            val right = camera.width - camera.project(4f, 10f).x
            assertEquals(left, right, absoluteTolerance = 0.1f)
        }
    }

    @Test
    fun theFloorReachesTheBottomOfTheScreen() {
        everyCamera { camera ->
            assertTrue(camera.project(2f, camera.nearestY).y > camera.height, "$camera")
        }
    }

    @Test
    fun theBallToThrowIsWholeAndHasRoomToDragBack() {
        for ((width, height) in sizes) {
            val camera = CourtCamera(width, height, CourtCamera.THROWING)
            val hand = BochasCourt.HAND
            val ball = camera.project(hand.x.toFloat(), hand.y.toFloat(), RADIUS)
            val radius = RADIUS * camera.scaleAt(hand.y.toFloat(), RADIUS)
            assertTrue(ball.y + radius < height * 0.75f, "$camera")
            assertTrue(radius >= 16 * camera.unit, "$camera")
        }
    }

    @Test
    fun allTheFarHalfIsSeenWhileMeasuring() {
        for ((width, height) in sizes) {
            val camera = CourtCamera(width, height, CourtCamera.MEASURING)
            for (x in listOf(1f, 3f)) {
                for (y in listOf(9.5f, 14.8f)) {
                    val ball = camera.project(x, y, RADIUS)
                    assertTrue(ball.x in 0f..width && ball.y in 0f..height, "$camera, $x, $y")
                }
            }
        }
    }

    @Test
    fun whatIsMeasuredIsAlwaysSeen() {
        val measured =
            listOf(
                listOf(Spot(2.0, 7.7), Spot(2.0, 7.3)),
                listOf(Spot(0.3, 7.6), Spot(3.81, 14.8)),
                listOf(Spot(2.0, 14.3), Spot(0.19, 3.0)),
                listOf(Spot(2.0, 6.0)),
            )
        for (spots in measured) {
            val progress = CourtCamera.progressToSee(spots)
            for ((width, height) in sizes) {
                val camera = CourtCamera(width, height, progress)
                for (spot in spots) {
                    val point = camera.project(spot.x.toFloat(), spot.y.toFloat())
                    assertTrue(point.x in 0f..width && point.y in 0f..height * 0.8f, "$camera, $spot, $point")
                }
            }
        }
    }

    @Test
    fun nearTheBackItIsMeasuredFromUpClose() {
        val spots = listOf(Spot(2.0, 12.0), Spot(1.4, 11.5), Spot(2.9, 13.0))
        assertEquals(CourtCamera.MEASURING, CourtCamera.progressToSee(spots))
    }

    @Test
    fun theSameSceneWithMorePixelsIsOnlyBigger() {
        val small = CourtCamera(390f, 560f, progress = 0.4f)
        val big = CourtCamera(1170f, 1680f, progress = 0.4f)
        val difference = big.project(1f, 9f, z = 0.5f) - small.project(1f, 9f, z = 0.5f) * 3f
        assertTrue(abs(difference.x) < 0.1f && abs(difference.y) < 0.1f, "$difference")
    }
}
