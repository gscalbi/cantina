package ar.com.cfbc.cantina.feature.menu.presentation.strip

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object StripSpec {
    const val RESIZE_MILLIS = 220
}

/** El pedido en curso para las pantallas de otra feature. Sin pedido no ocupa lugar. */
@Composable
fun OrderStripRoot(
    onClick: (orderId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrderStripViewModel = koinViewModel(),
) {
    val order by viewModel.state.collectAsStateWithLifecycle()
    val resize = if (rememberReducedMotion()) snap() else cantinaTween<IntSize>(StripSpec.RESIZE_MILLIS)
    Box(modifier = modifier.fillMaxWidth().animateContentSize(resize)) {
        order?.let { current ->
            val number = stringResource(Res.string.menu_follow_order, current.id)
            // Sin haber podido consultarlo, el título ya es el número.
            OrderStrip(
                status = current.title.asString(),
                detail = number.takeUnless { current.detail == null }.orEmpty(),
                onClick = { onClick(current.id) },
            )
        }
    }
}
