package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.cutlery
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_agua
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_bife
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_cola
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_emp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_fritas
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_garnish_fries
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_garnish_mash
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_garnish_salad
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_mila
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_nape
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_pizza
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_plate
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_pollo
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_ravioli
import ar.com.cfbc.cantina.core.designsystem.generated.resources.dish_shadow
import ar.com.cfbc.cantina.core.designsystem.generated.resources.escudo_cfbc
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** Platos dibujados como vectores propios: van en las escenas del pedido y en los productos sin foto. */
enum class DishArt(
    internal val resource: DrawableResource,
    internal val onPlate: Boolean = true,
) {
    Milanesa(Res.drawable.dish_mila),
    Ravioles(Res.drawable.dish_ravioli),
    Pollo(Res.drawable.dish_pollo),
    BifeACaballo(Res.drawable.dish_bife),
    Muzzarella(Res.drawable.dish_pizza),
    Napolitana(Res.drawable.dish_nape),
    Empanadas(Res.drawable.dish_emp),
    PapasFritas(Res.drawable.dish_fritas),
    GaseosaCola(Res.drawable.dish_cola, onPlate = false),
    Agua(Res.drawable.dish_agua, onPlate = false),
}

/** Guarniciones que acompañan a la milanesa, el pollo y el bife. */
enum class Garnish(
    internal val resource: DrawableResource,
) {
    Fries(Res.drawable.dish_garnish_fries),
    Salad(Res.drawable.dish_garnish_salad),
    Mash(Res.drawable.dish_garnish_mash),
}

/**
 * Plato visto desde arriba en un lienzo de 200 × 160: plato (o sombra para las botellas), [garnish] y comida.
 * Sin [dish] queda el plato vacío, que acompaña esperas, errores y pedidos rechazados. Con [photo] se ve solo la foto,
 * que ya trae su plato.
 */
@Composable
fun DishIllustration(
    dish: DishArt?,
    modifier: Modifier = Modifier,
    garnish: Garnish? = null,
    animateGarnish: Boolean = false,
    photo: DishPhoto? = null,
) {
    Box(modifier = modifier.aspectRatio(AspectSpec.DISH)) {
        if (photo != null) {
            Layer(photo.resource)
            return@Box
        }
        val base = if (dish?.onPlate == false) Res.drawable.dish_shadow else Res.drawable.dish_plate
        Layer(base)
        if (garnish != null) {
            val enter = if (animateGarnish) Modifier.enterOnChange(garnish, (-6).dp, 0.2f, 210) else Modifier
            Layer(garnish.resource, enter)
        }
        if (dish != null) Layer(dish.resource)
    }
}

@Composable
private fun BoxScope.Layer(
    resource: DrawableResource,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(resource),
        contentDescription = null,
        modifier = modifier.matchParentSize(),
        contentScale = ContentScale.FillBounds,
    )
}

/** El plato sobre un recuadro de mantel, para las listas. [dishModifier] va solo sobre el plato. */
@Composable
fun DishThumbnail(
    dish: DishArt?,
    modifier: Modifier = Modifier,
    garnish: Garnish? = null,
    photo: DishPhoto? = null,
    dishModifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(AspectSpec.DISH)
                .clip(RoundedCornerShape(12.dp))
                .cloth(tile = 24.dp)
                .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        DishIllustration(dish = dish, modifier = dishModifier, garnish = garnish, photo = photo)
    }
}

/**
 * La mesa del detalle: mantel, cubiertos a los lados y el plato servido al centro. Con [photo] va la foto, más grande y
 * sin cubiertos. Con [showCrest] suma el escudo del club, que se usa en las pantallas de bienvenida. [dishModifier] va
 * sobre el plato, por ejemplo para compartirlo con la carta.
 */
@Composable
fun DishTable(
    dish: DishArt?,
    modifier: Modifier = Modifier,
    garnish: Garnish? = null,
    showCrest: Boolean = false,
    dishModifier: Modifier = Modifier,
    animateGarnish: Boolean = false,
    photo: DishPhoto? = null,
) {
    Box(
        modifier = modifier.fillMaxWidth().height(if (photo == null) TableHeight else PhotoTableHeight).cloth(),
        contentAlignment = Alignment.Center,
    ) {
        if (photo == null) {
            Image(
                painter = painterResource(Res.drawable.cutlery),
                contentDescription = null,
                modifier = Modifier.widthIn(max = 316.dp).fillMaxWidth().aspectRatio(AspectSpec.CUTLERY),
                contentScale = ContentScale.FillBounds,
            )
        }
        DishIllustration(
            dish = dish,
            garnish = garnish,
            modifier = dishModifier.height(if (photo == null) 150.dp else 196.dp),
            animateGarnish = animateGarnish,
            photo = photo,
        )
        if (showCrest) CantinaCrest(modifier = Modifier.size(68.dp))
    }
}

/** Escudo del Conesa Foot Ball Club, sin cambios. */
@Composable
fun CantinaCrest(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.escudo_cfbc),
        contentDescription = null,
        modifier = modifier,
    )
}

private object AspectSpec {
    const val DISH = 200f / 160f
    const val CUTLERY = 320f / 160f
}

private val TableHeight = 156.dp
private val PhotoTableHeight = 208.dp
