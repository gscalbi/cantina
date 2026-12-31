package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import ar.com.cfbc.cantina.core.designsystem.rememberCrestImages

/**
 * La cancha en 3D. Solo dibuja. [scene] se lee recién al dibujar: con la bocha en movimiento no recompone (UI-8), y el
 * fondo queda guardado mientras la cámara no se mueva. [description] es lo que dice el lector de pantalla.
 */
@Composable
internal fun BochasCourtView(
    scene: () -> CourtScene,
    description: String,
    modifier: Modifier = Modifier,
) {
    val crest = rememberCrestImages()
    val backdrop = remember(crest) { CourtBackdrop(crest) }
    val pieces = remember { CourtPiecesPainter() }
    val currentScene by rememberUpdatedState(scene)
    val progress by remember { derivedStateOf { currentScene().camera } }
    Box(
        modifier =
            modifier.clipToBounds().semantics {
                contentDescription = description
                role = Role.Image
            },
    ) {
        Spacer(
            modifier =
                Modifier
                    .fillMaxSize()
                    // Capa propia: con la cámara quieta no se vuelve a trazar. Sin `Offscreen`, que con la cámara en
                    // movimiento pinta todo dos veces por cuadro.
                    .graphicsLayer()
                    .drawBehind {
                        drawIntoCanvas { backdrop.draw(it, CourtCamera(size.width, size.height, progress)) }
                    },
        )
        Spacer(
            modifier =
                Modifier.fillMaxSize().drawBehind {
                    drawIntoCanvas { pieces.draw(it, CourtCamera(size.width, size.height, progress), currentScene()) }
                },
        )
    }
}
