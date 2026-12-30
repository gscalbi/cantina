package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PlayingCard
import ar.com.cfbc.cantina.core.designsystem.cloth
import kotlin.math.abs

private object BannerSpec {
    const val CARD_TURN = 9f
    const val WIDE_FAN = 3
    val NarrowStep = 54.dp
    val CardDrop = 6.dp
}

/** [Room] es el de la sala, [Low] el de armar la mesa y [Tall] el del final del partido. */
internal enum class BannerSize(
    val height: Dp,
    val cardWidth: Dp,
    val cardStep: Dp,
) {
    Room(height = 150.dp, cardWidth = 84.dp, cardStep = 60.dp),
    Low(height = 112.dp, cardWidth = 84.dp, cardStep = 60.dp),
    Tall(height = 250.dp, cardWidth = 108.dp, cardStep = 70.dp),
}

/** Cartas en abanico sobre el mantel, de adorno. */
@Composable
internal fun CardBanner(
    cards: List<CardFace>,
    size: BannerSize,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val isTall = size == BannerSize.Tall
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (largeText && !isTall) minOf(size.height, 110.dp) else size.height)
                .cloth(),
        contentAlignment = if (isTall) Alignment.Center else Alignment.TopCenter,
    ) {
        // Más de tres cartas grandes van más juntas, para que entren en una pantalla angosta.
        val step = if (isTall && cards.size > BannerSpec.WIDE_FAN) BannerSpec.NarrowStep else size.cardStep
        CardFan(cards, size.cardWidth, step, Modifier.padding(top = if (isTall) 0.dp else 16.dp))
    }
}

/** Unas cartas abiertas en abanico, de adorno: el lector de pantalla no las dice. */
@Composable
internal fun CardFan(
    cards: List<CardFace>,
    cardWidth: Dp,
    cardStep: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.clearAndSetSemantics { }, contentAlignment = Alignment.TopCenter) {
        cards.forEachIndexed { index, card ->
            val fromCenter = index - cards.lastIndex / 2f
            PlayingCard(
                face = card,
                modifier =
                    Modifier
                        .offset(x = cardStep * fromCenter, y = BannerSpec.CardDrop * abs(fromCenter))
                        .rotate(BannerSpec.CARD_TURN * fromCenter)
                        .width(cardWidth),
            )
        }
    }
}
