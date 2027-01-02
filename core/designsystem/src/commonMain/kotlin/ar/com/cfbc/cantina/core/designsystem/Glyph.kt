package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_account
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_arrow
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_back
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_bag
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_bike
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_check
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_close
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_comment
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_edit
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_erase
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_fire
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_games
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_heart
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_heart_fill
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_home
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_minus
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_more
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_moto
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_next
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_note
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_phone
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_pin
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_plate
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_plus
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_search
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_star
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_star_fill
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_store
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_trash
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_undo
import ar.com.cfbc.cantina.core.designsystem.generated.resources.ic_work
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

internal val GlyphSize = 22.dp

/** Íconos de contorno del diseño (trazo de 1,9 sobre 24). */
enum class Glyph(
    internal val resource: DrawableResource,
) {
    Account(Res.drawable.ic_account),
    Phone(Res.drawable.ic_phone),
    Plus(Res.drawable.ic_plus),
    Minus(Res.drawable.ic_minus),
    Back(Res.drawable.ic_back),
    Arrow(Res.drawable.ic_arrow),
    Next(Res.drawable.ic_next),
    Check(Res.drawable.ic_check),
    Bag(Res.drawable.ic_bag),
    Store(Res.drawable.ic_store),
    Bike(Res.drawable.ic_bike),
    Edit(Res.drawable.ic_edit),
    Trash(Res.drawable.ic_trash),
    Note(Res.drawable.ic_note),
    Comment(Res.drawable.ic_comment),
    Pin(Res.drawable.ic_pin),
    Home(Res.drawable.ic_home),
    Work(Res.drawable.ic_work),
    Close(Res.drawable.ic_close),
    Star(Res.drawable.ic_star),
    Fire(Res.drawable.ic_fire),
    Moto(Res.drawable.ic_moto),
    Plate(Res.drawable.ic_plate),
    Games(Res.drawable.ic_games),
    More(Res.drawable.ic_more),
    Undo(Res.drawable.ic_undo),
    Erase(Res.drawable.ic_erase),

    /** El relleno de [Star], para marcarla. */
    StarFill(Res.drawable.ic_star_fill),
    Search(Res.drawable.ic_search),
    Heart(Res.drawable.ic_heart),

    /** El relleno de [Heart], para marcarlo. */
    HeartFill(Res.drawable.ic_heart_fill),
}

/** Un [Glyph] de 22 dp. [contentDescription] es `null` si es decorativo (UI-6). */
@Composable
fun GlyphIcon(
    glyph: Glyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(glyph.resource),
        contentDescription = contentDescription,
        modifier = modifier.size(GlyphSize),
        tint = tint,
    )
}

@Preview
@Composable
private fun GlyphPreview() {
    CantinaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph.entries.forEach { GlyphIcon(glyph = it, contentDescription = null) }
        }
    }
}
