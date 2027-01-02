package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGAffineTransformIdentity
import platform.CoreGraphics.CGAffineTransformMakeTranslation
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UIView
import platform.UIKit.UIViewAnimationOptionBeginFromCurrentState
import platform.UIKit.UIViewController
import platform.UIKit.accessibilityLabel
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController

private object TabBarSpec {
    const val SLIDE_SECONDS = 0.35
}

/** Un destino, con lo que le hace falta a la barra del sistema. */
internal data class Tab(
    val label: String,
    val description: String,
    val count: Int,
    val image: UIImage,
)

/**
 * La app de Compose, [content], con la barra del sistema encima y hermana de su vista: iOS 26 la dibuja con Liquid
 * Glass y los anteriores, con la barra común. Fuera de la barra, los toques llegan a Compose. Cuándo se ve y qué
 * muestra lo dice [SystemBottomBar].
 */
@OptIn(ExperimentalForeignApi::class)
class TabBarController(
    private val content: UIViewController,
) : UIViewController(nibName = null, bundle = null),
    UITabBarDelegateProtocol {
    private val bar = UITabBar()
    private var tabs = emptyList<Tab>()
    private var isBarVisible = false

    internal var onSelect: (index: Int) -> Unit = {}

    /** El alto que tapa, hasta el borde de abajo de la pantalla. */
    internal var barHeight by mutableStateOf(0.dp)
        private set

    override fun viewDidLoad() {
        super.viewDidLoad()
        addChildViewController(content)
        view.addSubview(content.view)
        content.didMoveToParentViewController(this)
        bar.delegate = this
        bar.hidden = true
        view.addSubview(bar)
        content.view.translatesAutoresizingMaskIntoConstraints = false
        bar.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activateConstraints(
            listOf(
                content.view.topAnchor.constraintEqualToAnchor(view.topAnchor),
                content.view.bottomAnchor.constraintEqualToAnchor(view.bottomAnchor),
                content.view.leadingAnchor.constraintEqualToAnchor(view.leadingAnchor),
                content.view.trailingAnchor.constraintEqualToAnchor(view.trailingAnchor),
                bar.bottomAnchor.constraintEqualToAnchor(view.bottomAnchor),
                bar.leadingAnchor.constraintEqualToAnchor(view.leadingAnchor),
                bar.trailingAnchor.constraintEqualToAnchor(view.trailingAnchor),
            ),
        )
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        barHeight = bar.bounds.useContents { size.height }.dp
    }

    override fun tabBar(
        tabBar: UITabBar,
        didSelectItem: UITabBarItem,
    ) = onSelect(didSelectItem.tag.toInt())

    internal fun show(
        newTabs: List<Tab>,
        tint: Int,
    ) {
        if (newTabs == tabs) return
        // Solo al entrar o salir Cantina cambian los destinos: un número nuevo no rehace la barra.
        if (newTabs.map { it.label } != tabs.map { it.label }) {
            val items = newTabs.mapIndexed { index, tab -> UITabBarItem(tab.label, tab.image, index.toLong()) }
            bar.setItems(items, animated = false)
        }
        tabs = newTabs
        bar.tintColor = tint.toUIColor()
        items().forEachIndexed { index, item ->
            val tab = newTabs[index]
            item.image = tab.image
            item.badgeValue = tab.count.takeIf { it > 0 }?.toString()
            item.badgeColor = tint.toUIColor()
            item.accessibilityLabel = tab.description
        }
    }

    internal fun select(index: Int) {
        bar.selectedItem = items().getOrNull(index)
    }

    /** Baja hasta salir de la pantalla y vuelve a subir. Sin [isAnimated], aparece y desaparece. */
    internal fun setBarVisible(
        isVisible: Boolean,
        isAnimated: Boolean,
    ) {
        if (isVisible == isBarVisible) return
        isBarVisible = isVisible
        val hiddenPlace = bar.bounds.useContents { CGAffineTransformMakeTranslation(0.0, size.height) }
        if (isVisible && bar.hidden) {
            bar.transform = hiddenPlace
            bar.hidden = false
        }
        UIView.animateWithDuration(
            duration = if (isAnimated) TabBarSpec.SLIDE_SECONDS else 0.0,
            delay = 0.0,
            options = UIViewAnimationOptionBeginFromCurrentState,
            animations = { bar.transform = if (isVisible) CGAffineTransformIdentity.readValue() else hiddenPlace },
            // Si volvió a pedirse mientras bajaba, queda a la vista.
            completion = { if (!isBarVisible) bar.hidden = true },
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun items() = bar.items.orEmpty() as List<UITabBarItem>
}

@Suppress("MagicNumber") // Los cuatro bytes de un color ARGB.
private fun Int.toUIColor(): UIColor {
    fun channel(shift: Int) = (this ushr shift and 0xFF) / 255.0
    return UIColor(red = channel(16), green = channel(8), blue = channel(0), alpha = channel(24))
}
