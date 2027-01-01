package ar.com.cfbc.cantina.core.designsystem

import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.allDrawableResources
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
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
    fun `no two products share the same original`() {
        assertThat(PhotoCredits.values.distinctBy { it.url }.size).isEqualTo(PhotoCredits.size)
    }

    @Test
    fun `a product has its photo with the author and a link to the original`() {
        val credit = dishPhoto("milanesa-napolitana")?.credit

        assertThat(credit?.text).isEqualTo("Horacio Cambeiro (CC BY-SA 3.0)")
        assertThat(credit?.url.orEmpty()).isEqualTo("https://commons.wikimedia.org/?curid=192302172")
    }

    @Test
    fun `the photo of a product is always the same instance so its row can be skipped`() {
        assertThat(dishPhoto("milanesa-napolitana")).isNotNull().isSameInstanceAs(dishPhoto("milanesa-napolitana"))
    }

    @Test
    fun `a product without a photo has none`() {
        assertThat(dishPhoto("mila")).isNull()
    }
}
