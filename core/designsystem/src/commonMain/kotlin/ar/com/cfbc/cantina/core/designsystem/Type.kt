package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dm_sans_bold
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dm_sans_regular
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dm_sans_semibold
import ar.com.cfbc.cantina.core.designsystem.generated.resources.fraunces_semibold
import org.jetbrains.compose.resources.Font

private val RegularWeight = FontWeight(450)
private val SemiBoldWeight = FontWeight(650)
private val BoldWeight = FontWeight(750)
private val DisplayWeight = FontWeight(680)

private object LineHeights {
    const val DISPLAY = 1.12f
    const val READING = 1.38f
}

/** Fraunces para identidad, títulos y platos; DM Sans para leer, acciones y precios. Ambas con licencia OFL. */
@Composable
internal fun cantinaTypography(): Typography {
    val fraunces = FontFamily(Font(Res.font.fraunces_semibold, DisplayWeight))
    val dmSans =
        FontFamily(
            Font(Res.font.dm_sans_regular, RegularWeight),
            Font(Res.font.dm_sans_semibold, SemiBoldWeight),
            Font(Res.font.dm_sans_bold, BoldWeight),
        )

    fun display(size: TextUnit) =
        TextStyle(
            fontFamily = fraunces,
            fontWeight = DisplayWeight,
            fontSize = size,
            lineHeight = size * LineHeights.DISPLAY,
            letterSpacing = (-0.035).em,
        )

    fun text(
        size: TextUnit,
        weight: FontWeight,
    ) = TextStyle(
        fontFamily = dmSans,
        fontWeight = weight,
        fontSize = size,
        lineHeight = size * LineHeights.READING,
    )
    return Typography(
        headlineLarge = display(30.sp),
        headlineMedium = display(25.sp),
        headlineSmall = display(23.sp),
        titleLarge = display(20.sp),
        titleMedium = text(18.sp, BoldWeight),
        titleSmall = text(17.sp, BoldWeight),
        bodyLarge = text(16.sp, RegularWeight),
        bodyMedium = text(15.sp, RegularWeight),
        bodySmall = text(14.sp, RegularWeight),
        labelLarge = text(17.sp, BoldWeight),
        labelMedium = text(16.sp, SemiBoldWeight),
        labelSmall = text(14.sp, SemiBoldWeight),
    )
}
