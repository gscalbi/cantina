package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage
import platform.UIKit.UIImageRenderingMode
import kotlin.math.roundToInt

/** El ícono de una barra de iOS mide esto. */
private val TabImageSize = 26.dp

/** La barra la pone [SystemBottomBar]. Acá la pantalla llega hasta el borde de abajo y recibe el lugar que tapa. */
@Composable
actual fun BottomBarFrame(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    modifier: Modifier,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val isKeyboardOpen = isKeyboardOpen()
    val controller = LocalUIViewController.current.parentViewController as TabBarController
    Box(modifier = if (isKeyboardOpen) modifier else modifier.overBottomInset(WindowInsets.safeDrawing)) {
        content(PaddingValues(bottom = if (isKeyboardOpen) 0.dp else controller.barHeight))
    }
}

@Composable
actual fun SystemBottomBar(
    items: List<BottomBarItem>,
    selectedIndex: Int?,
    onSelect: (index: Int) -> Unit,
) {
    val controller = LocalUIViewController.current.parentViewController as TabBarController
    val tabs = items.map { Tab(it.label, it.description, it.count, rememberTabImage(it.glyph)) }
    val isVisible = selectedIndex != null && !isKeyboardOpen()
    val isAnimated = !rememberReducedMotion()
    val tint = MaterialTheme.colorScheme.primary.toArgb()
    SideEffect {
        controller.onSelect = onSelect
        controller.show(tabs, tint)
        if (selectedIndex != null) controller.select(selectedIndex)
        controller.setBarVisible(isVisible, isAnimated)
    }
}

/** La raíz de la app ya dejó libre este margen: la pantalla lo recupera, en vez de sumarlo otra vez. */
private fun Modifier.overBottomInset(insets: WindowInsets): Modifier =
    layout { measurable, constraints ->
        val height = constraints.maxHeight + insets.getBottom(this)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
    }

/** Nuestro ícono como plantilla: el sistema lo pinta según esté elegido o no. */
@Composable
private fun rememberTabImage(glyph: Glyph): UIImage {
    val painter = painterResource(glyph.resource)
    val density = LocalDensity.current.density
    return remember(painter, density) { painter.toTemplateImage(Density(density)) }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun Painter.toTemplateImage(density: Density): UIImage {
    val side = with(density) { TabImageSize.toPx() }.roundToInt()
    val bitmap = ImageBitmap(side, side)
    val size = Size(side.toFloat(), side.toFloat())
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), size) { draw(size) }
    val png = checkNotNull(Image.makeFromBitmap(bitmap.asSkiaBitmap()).encodeToData()).bytes
    val data = png.usePinned { NSData.create(bytes = it.addressOf(0), length = png.size.toULong()) }
    return UIImage(data = data, scale = density.density.toDouble())
        .imageWithRenderingMode(UIImageRenderingMode.UIImageRenderingModeAlwaysTemplate)
}
