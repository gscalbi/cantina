package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_score
import org.jetbrains.compose.resources.stringResource

private object SignSpec {
    val Border = 2.dp
    val Shape = RoundedCornerShape(12.dp)
    val Ball = 16.dp
    val MinName = 8.sp
}

/** Un cartel blanco con el borde de tinta, como los que van sobre la cancha. */
internal fun Modifier.courtSign(): Modifier =
    background(CourtColors.Paper, SignSpec.Shape).border(SignSpec.Border, CourtColors.Ink, SignSpec.Shape)

/** Un jugador, sus tantos y las bochas que le quedan, pintadas de [color]. */
@Composable
internal fun BochasScore(
    name: String,
    points: Int,
    left: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(Res.string.bochas_score, name, points, left)
    Column(
        modifier =
            modifier
                .courtSign()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val typography = MaterialTheme.typography
            val nameStyle = typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            Text(
                text = name,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                color = CourtColors.Ink,
                // Con letra grande o un nombre largo se achica lo justo para que entren los dos carteles.
                autoSize = TextAutoSize.StepBased(SignSpec.MinName, nameStyle.fontSize),
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                maxLines = 1,
                style = nameStyle,
            )
            Text(
                text = points.toString(),
                modifier = Modifier.alignByBaseline(),
                color = CourtColors.Ink,
                maxLines = 1,
                style = typography.headlineSmall,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(BochasHand.BOCHAS_EACH) { index ->
                val isLeft = index < left
                val border = if (isLeft) CourtColors.Ink else MaterialTheme.colorScheme.outline
                Spacer(
                    Modifier
                        .size(SignSpec.Ball)
                        .background(if (isLeft) color else CourtColors.Paper, CircleShape)
                        .border(SignSpec.Border, border, CircleShape),
                )
            }
        }
    }
}
