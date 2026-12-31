package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.Spot
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class ThrowActionsTest {
    @Test
    fun `every spot of the court can be told`() {
        assertThat(BochasCourt.HAND.placeTexts().first()).isEqualTo("0,0")
        assertThat(BochasCourt.DEFAULT_BOCHIN.placeTexts().first()).isEqualTo("13,2")
        assertThat(Spot(0.0, 0.0).placeTexts().first()).isEqualTo("2,3")
    }
}
