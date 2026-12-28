package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishIllustration
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.designsystem.OrderSceneIllustration
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_at
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_rejected

private val SceneWidth = 88.dp

private object BannerPreviewSpec {
    const val ID = 22
}

/** La franja del inicio con el pedido en curso: toda lleva al seguimiento. */
@Composable
internal fun OrderBanner(
    order: ActiveOrderUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art =
            Modifier
                .width(SceneWidth)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
        if (order.scene == null) {
            DishIllustration(dish = null, modifier = art)
        } else {
            OrderSceneIllustration(scene = order.scene, dish = order.dish, modifier = art)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = order.title.asString(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 21.sp),
            )
            order.detail?.let {
                Text(
                    text = it.asString(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        GlyphIcon(Glyph.Next, contentDescription = null)
    }
}

@Composable
private fun BannerPreview(order: ActiveOrderUi) {
    CantinaTheme {
        OrderBanner(order = order, onClick = {})
    }
}

@Preview
@Composable
private fun BannerKitchenPreview() =
    BannerPreview(
        ActiveOrderUi(
            id = BannerPreviewSpec.ID.toLong(),
            title = UiText.Resource(Res.string.menu_follow_kitchen),
            detail = UiText.Resource(Res.string.menu_follow_order_at, listOf(BannerPreviewSpec.ID, "21:05")),
            scene = OrderScene.Cooking,
            dish = DishArt.Milanesa,
        ),
    )

@Preview
@Composable
private fun BannerRejectedPreview() =
    BannerPreview(
        ActiveOrderUi(
            id = BannerPreviewSpec.ID.toLong(),
            title = UiText.Resource(Res.string.menu_follow_rejected),
            detail = UiText.Resource(Res.string.menu_follow_order_at, listOf(BannerPreviewSpec.ID, "21:05")),
        ),
    )
