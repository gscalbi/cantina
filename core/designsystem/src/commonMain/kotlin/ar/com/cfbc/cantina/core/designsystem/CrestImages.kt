package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.escudo_cfbc
import org.jetbrains.compose.resources.imageResource

/** El escudo para dibujar dentro de una escena, ya achicado a varios tamaños: de un solo salto las letras se cortan. */
class CrestImages internal constructor(
    crest: ImageBitmap,
) {
    private val images = List(HALVINGS) { crest.shrunkTo(crest.width shr it) }

    /** El más chico que alcanza para dibujarlo de [side] píxeles. */
    fun atLeast(side: Float): ImageBitmap = images.lastOrNull { it.width >= side } ?: images.first()

    private companion object {
        const val HALVINGS = 5
    }
}

@Composable
fun rememberCrestImages(): CrestImages {
    val crest = imageResource(Res.drawable.escudo_cfbc)
    return remember(crest) { CrestImages(crest) }
}
