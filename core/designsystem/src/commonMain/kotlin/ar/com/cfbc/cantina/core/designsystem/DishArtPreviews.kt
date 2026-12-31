@file:Suppress("TooManyFunctions") // Un preview por plato (UI-10).

package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview
@Composable
private fun DishMilanesaPreview() = DishPreview(DishArt.Milanesa, Garnish.Fries)

@Preview
@Composable
private fun DishMilanesaSaladPreview() = DishPreview(DishArt.Milanesa, Garnish.Salad)

@Preview
@Composable
private fun DishMilanesaMashPreview() = DishPreview(DishArt.Milanesa, Garnish.Mash)

@Preview
@Composable
private fun DishRavioliPreview() = DishPreview(DishArt.Ravioles)

@Preview
@Composable
private fun DishPolloPreview() = DishPreview(DishArt.Pollo, Garnish.Fries)

@Preview
@Composable
private fun DishBifePreview() = DishPreview(DishArt.BifeACaballo, Garnish.Fries)

@Preview
@Composable
private fun DishPizzaPreview() = DishPreview(DishArt.Muzzarella)

@Preview
@Composable
private fun DishNapolitanaPreview() = DishPreview(DishArt.Napolitana)

@Preview
@Composable
private fun DishEmpanadasPreview() = DishPreview(DishArt.Empanadas)

@Preview
@Composable
private fun DishFriesPreview() = DishPreview(DishArt.PapasFritas)

@Preview
@Composable
private fun DishColaPreview() = DishPreview(DishArt.GaseosaCola)

@Preview
@Composable
private fun DishAguaPreview() = DishPreview(DishArt.Agua)

@Preview
@Composable
private fun DishEmptyPreview() = DishPreview(null)

@Preview
@Composable
private fun DishTablePreview() {
    CantinaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DishTable(dish = DishArt.Milanesa, garnish = Garnish.Salad)
            DishTable(dish = null, showCrest = true)
            DishTable(dish = null, photo = dishPhoto("milanesa-napolitana"))
        }
    }
}

@Preview
@Composable
private fun DishThumbnailPreview() {
    CantinaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DishThumbnail(dish = null, modifier = Modifier.width(108.dp), photo = dishPhoto("milanesa-napolitana"))
            DishThumbnail(dish = DishArt.Milanesa, modifier = Modifier.width(108.dp), garnish = Garnish.Salad)
            DishThumbnail(dish = null, modifier = Modifier.width(108.dp))
        }
    }
}

@Preview
@Composable
private fun CrestPreview() {
    CantinaTheme {
        Row { CantinaCrest(modifier = Modifier.size(58.dp)) }
    }
}

@Composable
private fun DishPreview(
    dish: DishArt?,
    garnish: Garnish? = null,
) {
    CantinaTheme {
        DishIllustration(dish = dish, garnish = garnish, modifier = Modifier.size(width = 200.dp, height = 160.dp))
    }
}
