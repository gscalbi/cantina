package ar.com.cfbc.cantina.core.designsystem

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SceneMotionTest {
    @Test
    fun `a barely negative time starts the loop instead of running past its last key`() {
        val loop = Loop(period = 1.5f, Key(0f, Pose(x = 7f)), Key(1f, Pose(x = 9f)))

        assertThat(loop.at(-0.00000003f).x).isEqualTo(7f)
    }
}
