package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** La foto ilustrativa de un producto. Sus licencias piden nombrar a los autores y enlazar los originales. */
@Immutable
class DishPhoto internal constructor(
    internal val resource: DrawableResource,
    val credits: List<PhotoCredit>,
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
    PhotoCredits.mapValues { (id, credits) -> DishPhoto(Res.allDrawableResources.getValue(photoFile(id)), credits) }
}

internal fun photoFile(productId: String) = "photo_" + productId.replace('-', '_')

/** Por id de producto. El detalle de cada original está en `files/licencias/fotos.txt`. */
internal val PhotoCredits: Map<String, List<PhotoCredit>> =
    mapOf(
        "milanesa" to
            listOf(
                PhotoCredit("Ben Tavener (CC BY 2.0)", 28851175),
                PhotoCredit("Tarasna0922 (CC BY-SA 4.0)", 158387631),
            ),
        "milanesa-caballo" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 205604395)),
        "milanesa-napolitana" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 192302172)),
        "milanesa-suiza" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 183583176)),
        "bife-chorizo" to listOf(PhotoCredit("Thomas Hobbs (CC BY-SA 2.0)", 2582238)),
        "pollo-plancha" to listOf(PhotoCredit("Gerda Arendt (CC0)", 145083096)),
        "milanesa-merluza" to listOf(PhotoCredit("Ezarate (CC BY-SA 4.0)", 50321978)),
        "pizza-muzzarella" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 201784634)),
        "pizza-especial" to listOf(PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 181116852)),
        "pizza-napolitana" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 192015165)),
        "pizza-calabresa" to listOf(PhotoCredit("Horacio Cambeiro (CC BY 4.0)", 171347478)),
        "pizza-anchoas" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 199357726)),
        "pizza-fugazzeta" to listOf(PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 178397473)),
        "pizza-palmitos" to
            listOf(
                PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 201784634),
                PhotoCredit("mhoenig (CC BY-SA 3.0)", 29408125),
            ),
        "pizza-anana" to listOf(PhotoCredit("Elsie Hui (CC BY 2.0)", 126247256)),
        "pizza-roquefort" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 165441076)),
        "pizza-tres-quesos" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 204374092)),
        "ravioles" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200227476)),
        "sorrentinos" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 195947695)),
        "tallarines" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 190229309)),
        "noquis" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 165947526)),
        "sandwich-milanesa" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 197604640)),
        "hamburguesa" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 195389163)),
        "carlitos" to
            listOf(
                PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 179384865),
                PhotoCredit("Tarasna0922 (CC BY-SA 4.0)", 158387631),
            ),
        "juanacho" to listOf(PhotoCredit("24 WA GN 24 (CC BY-SA 3.0)", 25166442)),
        "empanada" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 190615950)),
        "picada-caliente" to
            listOf(
                PhotoCredit("Krista (CC BY 2.0)", 50580730),
                PhotoCredit("Tamorlan (CC BY 3.0)", 7693947),
                PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200515512),
            ),
        "picada-fria" to listOf(PhotoCredit("Missvain (CC BY 4.0)", 130017874)),
        "rabas" to listOf(PhotoCredit("Tamorlan (CC BY 3.0)", 7693947)),
        "bastones-muzzarella" to listOf(PhotoCredit("Famartin (CC BY-SA 4.0)", 67916430)),
        "crocante-pollo" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 200515512)),
        "papas-fritas" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 190435914)),
        "papas-cheddar" to listOf(PhotoCredit("Krista (CC BY 2.0)", 50580730)),
        "ensalada-tres" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 199358659)),
        "ensalada-completa" to listOf(PhotoCredit("Heather Cowper (CC BY 2.0)", 9946868)),
        "tortilla" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 4.0)", 186899465)),
        "omelette" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 198125597)),
        "flan" to listOf(PhotoCredit("Horacio Cambeiro (CC BY 3.0)", 180541657)),
        "budin-pan" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 196846057)),
        "postre-helado" to
            listOf(
                PhotoCredit("Just a Man (CC BY 4.0)", 199789220),
                PhotoCredit("Tarasna0922 (CC BY-SA 4.0)", 158387631),
            ),
        "bocha-helado" to listOf(PhotoCredit("star5112 (CC BY-SA 2.0)", 34945699)),
        "queso-dulce" to listOf(PhotoCredit("Horacio Cambeiro (CC BY-SA 3.0)", 201463253)),
        "frutillas-crema" to listOf(PhotoCredit("Friviere (CC BY-SA 3.0)", 48227713)),
        "panqueques" to listOf(PhotoCredit("Микола Василечко (CC BY-SA 4.0)", 187391073)),
        "don-pedro" to listOf(PhotoCredit("Juan Emilio Prades Bel (CC BY-SA 4.0)", 120344899)),
        "gaseosa" to listOf(PhotoCredit("Loupeznik (CC BY-SA 3.0)", 15971478)),
        "agua-saborizada" to listOf(PhotoCredit("Tony Webster (CC BY 2.0)", 160442330)),
        "agua-mineral" to listOf(PhotoCredit("Philsacor (CC0)", 190017180)),
        "brahma-litro" to listOf(PhotoCredit("Rjh1962 (CC BY-SA 3.0)", 977622)),
        "stella-litro" to listOf(PhotoCredit("Rjh1962 (CC BY-SA 3.0)", 977622)),
        "brahma-lata" to listOf(PhotoCredit("Rjh1962 (CC BY-SA 3.0)", 977622)),
        "quilmes-negra-lata" to listOf(PhotoCredit("Matthew Trevithick (CC BY-SA 3.0)", 3652242)),
        "imperial-lata" to listOf(PhotoCredit("misterkong (CC BY-SA 3.0)", 26183531)),
        "vino-casa" to listOf(PhotoCredit("Davide Restivo (CC BY-SA 2.0)", 11654357)),
        "vino-moras" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-alma-mora" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-alma-mora-reserva" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-dada" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-arboles" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-rutini" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-dv-catena" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-trumpeter" to listOf(PhotoCredit("Angelus (CC BY-SA 3.0)", 15770901)),
        "vino-santa-julia" to listOf(PhotoCredit("Lirons1234 (CC BY-SA 4.0)", 64978228)),
        "vino-dilema" to listOf(PhotoCredit("Lirons1234 (CC BY-SA 4.0)", 64978228)),
    )
