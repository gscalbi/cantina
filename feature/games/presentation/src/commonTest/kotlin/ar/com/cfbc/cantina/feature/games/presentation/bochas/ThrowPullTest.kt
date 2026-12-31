package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.distanceTo
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test

class ThrowPullTest {
    private val reach = reachWithin(room = 500f)

    @Test
    fun `going back to where the finger was put cancels`() {
        assertThat(pullOf(dx = 0f, dy = 0f, reach)).isNull()
        assertThat(pullOf(dx = 60f, dy = 8f, reach)).isNull()
        assertThat(pullOf(dx = 0f, dy = -120f, reach)).isNull()
        assertThat(pullOf(dx = 0f, dy = 8.5f, reach)).isNotNull()
    }

    @Test
    fun `the farther the finger the stronger the throw up to the most the engine takes`() {
        val powers = listOf(10f, 14f, 60f, 99f, 140f, 184f, 400f).map { checkNotNull(pullOf(0f, it, reach)).power }

        assertThat(powers).isEqualTo(listOf(0, 0, 271, 500, 741, BochasMove.MAX_POWER, BochasMove.MAX_POWER))
    }

    @Test
    fun `the length counts in any direction`() {
        assertThat(checkNotNull(pullOf(dx = 60f, dy = 80f, reach)).power)
            .isEqualTo(checkNotNull(pullOf(dx = 0f, dy = 100f, reach)).power)
    }

    @Test
    fun `it goes to the side opposite to the finger`() {
        val right = checkNotNull(pullOf(dx = -30f, dy = 100f, reach))
        val left = checkNotNull(pullOf(dx = 30f, dy = 100f, reach))

        assertThat(checkNotNull(pullOf(dx = 0f, dy = 100f, reach)).aim).isEqualTo(0)
        // atan(0.3) * 0.42 = 0.1224 radianes, sobre una pendiente máxima de 0.3.
        assertThat(right.aim).isEqualTo(410)
        assertThat(left.aim).isEqualTo(-right.aim)
    }

    @Test
    fun `a finger almost at the side is still a throw the engine takes`() {
        val pull = checkNotNull(pullOf(dx = -300f, dy = 9f, reach))

        assertThat(pull).isEqualTo(ThrowPull(aim = BochasMove.MAX_AIM, power = BochasMove.MAX_POWER))
        assertThat(BochasMove(BochasThrow.ARRIME, pull.aim, pull.power).isInRange).isEqualTo(true)
    }

    @Test
    fun `with little room below the finger all the power is within reach`() {
        val short = reachWithin(room = 110f)

        assertThat(checkNotNull(pullOf(0f, 110f, short)).power).isEqualTo(BochasMove.MAX_POWER)
        assertThat(checkNotNull(pullOf(0f, 60f, short)).power).isBetween(1, BochasMove.MAX_POWER - 1)
    }

    @Test
    fun `without any room the power still grows little by little`() {
        val none = reachWithin(room = -20f)

        assertThat(checkNotNull(pullOf(0f, 40f, none)).power).isLessThan(500)
    }

    @Test
    fun `the line grows with the power and only a bochazo goes up`() {
        val weak = ThrowPull(aim = 0, power = 0)
        val strong = ThrowPull(aim = 0, power = BochasMove.MAX_POWER)

        fun ThrowPull.length() = BochasCourt.HAND.distanceTo(toCourtAim(BochasThrow.ARRIME).to)
        assertThat(strong.length()).isGreaterThan(weak.length())
        assertThat(strong.toCourtAim(BochasThrow.ARRIME).height).isEqualTo(0.0)
        assertThat(strong.toCourtAim(BochasThrow.BOCHAZO).height)
            .isGreaterThan(weak.toCourtAim(BochasThrow.BOCHAZO).height)
    }

    @Test
    fun `the line does not tell where the bocha stops`() {
        val longest = ThrowPull(aim = 0, power = BochasMove.MAX_POWER).toCourtAim(BochasThrow.ARRIME)

        // Con toda la fuerza la bocha llega al fondo: la línea termina bastante antes.
        assertThat(longest.to.y).isLessThan(BochasCourt.LENGTH / 2 + 1)
    }
}
