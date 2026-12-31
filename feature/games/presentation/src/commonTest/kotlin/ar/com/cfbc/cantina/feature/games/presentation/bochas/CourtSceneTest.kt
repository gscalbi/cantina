package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import assertk.assertions.isNull
import kotlin.test.Test

class CourtSceneTest {
    private val bochin = Spot(2.0, 12.0)
    private val hand =
        BochasHand(
            starter = Me,
            bochin = bochin,
            played =
                listOf(
                    PlayedBocha(Me, Spot(2.0, 10.0)),
                    PlayedBocha(Rival, Spot(2.0, 13.0)),
                    PlayedBocha(Me, Spot(2.0, 11.5)),
                ),
        )

    @Test
    fun `the best bocha of each one is measured when the hand is over`() {
        val over = hand.copy(turn = null, result = BochasHandResult(Me, points = 1))

        assertThat(over.toCourtMeasure()).isEqualTo(CourtMeasure(bochin, Spot(2.0, 11.5), rival = Spot(2.0, 13.0)))
    }

    @Test
    fun `nothing is measured during the hand or when it does not count`() {
        val void = hand.copy(turn = null, result = BochasHandResult(winner = null, points = 0))

        assertThat(hand.toCourtMeasure()).isNull()
        assertThat(void.toCourtMeasure()).isNull()
    }

    @Test
    fun `without bochas of the other one only the winner is measured`() {
        val mine = hand.played.filter { it.player == Me }
        val alone = hand.copy(played = mine, turn = null, result = BochasHandResult(Me, points = 2))

        assertThat(alone.toCourtMeasure()).isEqualTo(CourtMeasure(bochin, Spot(2.0, 11.5)))
    }

    @Test
    fun `a far bocha of the other one does not move the camera away from what scores`() {
        val far = hand.played.map { if (it.player == Rival) it.copy(spot = Spot(0.4, 4.0)) else it }
        val over = hand.copy(played = far, turn = null, result = BochasHandResult(Me, points = 2))
        val near = over.copy(bochin = Spot(2.0, 7.7), played = far + PlayedBocha(Me, Spot(2.0, 7.2)))

        assertThat(hand.toCameraProgress()).isEqualTo(CourtCamera.THROWING)
        assertThat(over.toCameraProgress()).isEqualTo(CourtCamera.MEASURING)
        assertThat(near.toCameraProgress()).isLessThan(CourtCamera.MEASURING)
    }
}
