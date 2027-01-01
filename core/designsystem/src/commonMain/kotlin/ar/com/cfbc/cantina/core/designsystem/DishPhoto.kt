package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.painterResource

/** La foto ilustrativa de un producto. Su licencia pide nombrar al autor y enlazar el original. */
@Immutable
class DishPhoto internal constructor(
    internal val resource: DrawableResource,
    val credit: PhotoCredit,
)

/** [text] es el autor y su licencia; [url], la página del original en Wikimedia Commons. */
@Immutable
class PhotoCredit internal constructor(
    val text: String,
    pageId: Int,
) {
    val url = "https://commons.wikimedia.org/?curid=$pageId"
}

/** La foto del producto de la carta con ese id, o `null` si no tiene. Siempre es la misma instancia. */
fun dishPhoto(productId: String): DishPhoto? = Photos[productId]

@OptIn(ExperimentalResourceApi::class)
private val Photos by lazy {
    PhotoCredits.mapValues { (id, credit) -> DishPhoto(Res.allDrawableResources.getValue(photoFile(id)), credit) }
}

/** La foto entera, en su mesa, en 4:3. El ancho lo pone quien la usa. */
@Composable
fun DishPhotoImage(
    photo: DishPhoto,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(photo.resource),
        contentDescription = null,
        modifier = modifier.aspectRatio(AspectSpec.PHOTO),
    )
}

internal fun photoFile(productId: String) = "photo_" + productId.replace('-', '_')

/** Por id de producto. El detalle de cada original está en `files/licencias/fotos.txt`. */
internal val PhotoCredits: Map<String, PhotoCredit> =
    mapOf(
        "milanesa" to PhotoCredit("JIP (CC BY-SA 4.0)", 98767440),
        "milanesa-caballo" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 205604395),
        "milanesa-napolitana" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 192302172),
        "milanesa-suiza" to PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 183583176),
        "bife-chorizo" to PhotoCredit("Thomas Hobbs (CC BY-SA 2.0)", 2582238),
        "pollo-plancha" to PhotoCredit("TrainSimFan (CC BY-SA 4.0)", 56666059),
        "milanesa-merluza" to PhotoCredit("JIP (CC BY-SA 4.0)", 85936641),
        "pizza-muzzarella" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 201784596),
        "pizza-especial" to PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 181116852),
        "pizza-napolitana" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 192015188),
        "pizza-calabresa" to PhotoCredit("Horacio Cambeiro (CC BY 4.0)", 171347478),
        "pizza-anchoas" to PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 186876460),
        "pizza-fugazzeta" to PhotoCredit("Aleposta (CC BY-SA 3.0)", 95532927),
        "pizza-palmitos" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 198407607),
        "pizza-anana" to PhotoCredit("Weetjesman (CC BY-SA 4.0)", 64875934),
        "pizza-roquefort" to PhotoCredit("Sentimentalna (CC BY-SA 4.0)", 179161483),
        "pizza-tres-quesos" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 204373951),
        "ravioles" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200227476),
        "sorrentinos" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 195947695),
        "tallarines" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 190229309),
        "noquis" to PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 165947526),
        "sandwich-milanesa" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 202267749),
        "hamburguesa" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 195389163),
        "carlitos" to PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 179384865),
        "juanacho" to PhotoCredit("24 WA GN 24 (CC BY-SA 3.0)", 25166442),
        "empanada" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200761157),
        "picada-caliente" to PhotoCredit("E4024 (CC BY-SA 4.0)", 44248823),
        "picada-fria" to PhotoCredit("Gdiaz (dominio público)", 3482019),
        "rabas" to PhotoCredit("Luis Lafuente Agudín (CC BY-SA 4.0)", 58280800),
        "bastones-muzzarella" to PhotoCredit("Famartin (CC BY-SA 4.0)", 67916430),
        "crocante-pollo" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200515512),
        "papas-fritas" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 190435914),
        "papas-cheddar" to PhotoCredit("Krista (CC BY 2.0)", 50580730),
        "ensalada-tres" to PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 184311068),
        "ensalada-completa" to PhotoCredit("Heather Cowper (CC BY 2.0)", 9946868),
        "tortilla" to PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 186899465),
        "omelette" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 198125597),
        "flan" to PhotoCredit("BokuAlec (CC BY-SA 3.0)", 2027535),
        "budin-pan" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 196846057),
        "postre-helado" to PhotoCredit("Karstenschilder (CC BY-SA 4.0)", 50378664),
        "bocha-helado" to PhotoCredit("star5112 (CC BY-SA 2.0)", 34945699),
        "queso-dulce" to PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 201463253),
        "frutillas-crema" to PhotoCredit("HaJunkiyada (CC BY-SA 4.0)", 182116094),
        "panqueques" to PhotoCredit("pauk (CC BY-SA 3.0)", 7985918),
        "don-pedro" to PhotoCredit("Juan Emilio Prades Bel (CC BY-SA 4.0)", 120344899),
        "gaseosa" to PhotoCredit("pic_p_ter (dominio público)", 803062),
        "agua-saborizada" to PhotoCredit("Pixel.la (CC0)", 51439383),
        "agua-mineral" to PhotoCredit("Gabecollett (CC BY-SA 4.0)", 59384350),
        "brahma-litro" to PhotoCredit("Bahnfrend (CC BY-SA 4.0)", 186676663),
        "stella-litro" to PhotoCredit("Bahnfrend (CC BY-SA 4.0)", 198631578),
        "brahma-lata" to PhotoCredit("No Swan So Fine (CC BY-SA 4.0)", 199255711),
        "quilmes-negra-lata" to PhotoCredit("Alice Donovan Rouse (CC0)", 61876136),
        "imperial-lata" to PhotoCredit("Bart Everson (CC BY 2.0)", 140534283),
        "vino-casa" to PhotoCredit("Abi Skipp (CC BY 2.0)", 11627731),
        "vino-moras" to PhotoCredit("Missvain (CC BY 4.0)", 72429245),
        "vino-alma-mora" to PhotoCredit("Edal Anton Lefterov (CC BY-SA 3.0)", 9928629),
        "vino-alma-mora-reserva" to PhotoCredit("Levan Davlianidze (CC BY 4.0)", 197293379),
        "vino-dada" to PhotoCredit("Serge Esteve (CC0)", 62049760),
        "vino-arboles" to PhotoCredit("Jamie Street (CC0)", 61889663),
        "vino-rutini" to PhotoCredit("Davide Restivo (CC BY-SA 2.0)", 11654357),
        "vino-dv-catena" to PhotoCredit("Don LaVange (CC BY-SA 2.0)", 20253818),
        "vino-trumpeter" to PhotoCredit("Jon Sullivan (dominio público)", 25990),
        "vino-santa-julia" to PhotoCredit("Photokid261 (CC BY-SA 4.0)", 37657028),
        "vino-dilema" to PhotoCredit("Uwe Aranas (CC BY-SA 3.0)", 48615742),
    )
