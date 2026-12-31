package ar.com.cfbc.cantina.core.designsystem

import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.allDrawableResources
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.test.Test

class DishPhotoTest {
    @OptIn(ExperimentalResourceApi::class)
    @Test
    fun `every photo has its credit and every credit has its photo`() {
        val photos = Res.allDrawableResources.keys.filter { it.startsWith("photo_") }

        assertThat(PhotoCredits.keys.map(::photoFile).toSet()).isEqualTo(photos.toSet())
    }

    @Test
    fun `a product without a photo has none`() {
        assertThat(dishPhoto("mila")).isNull()
    }
}
