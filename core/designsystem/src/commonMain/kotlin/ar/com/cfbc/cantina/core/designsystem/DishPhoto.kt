package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Immutable
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** La foto ilustrativa de un producto. [credit] nombra a sus autores y su licencia, que piden que se los mencione. */
@Immutable
class DishPhoto internal constructor(
    internal val resource: DrawableResource,
    val credit: String,
)

/** La foto del producto de la carta con ese id, o `null` si no tiene. */
@OptIn(ExperimentalResourceApi::class)
fun dishPhoto(productId: String): DishPhoto? {
    val credit = PhotoCredits[productId] ?: return null
    return DishPhoto(Res.allDrawableResources.getValue(photoFile(productId)), credit)
}

internal fun photoFile(productId: String) = "photo_" + productId.replace('-', '_')

/** Por id de producto. El enlace a cada original está en `files/licencias/fotos.txt`. */
internal val PhotoCredits: Map<String, String> =
    mapOf(
        "milanesa" to "Ben Tavener (CC BY 2.0), Tarasna0922 (CC BY-SA 4.0)",
        "milanesa-caballo" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "milanesa-napolitana" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "milanesa-suiza" to "Horacio Cambeiro (CC BY-SA 4.0)",
        "bife-chorizo" to "Thomas Hobbs (CC BY-SA 2.0)",
        "pollo-plancha" to "Gerda Arendt (CC0)",
        "milanesa-merluza" to "Ezarate (CC BY-SA 4.0)",
        "pizza-muzzarella" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "pizza-especial" to "Horacio Cambeiro (CC BY 3.0)",
        "pizza-napolitana" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "pizza-calabresa" to "Horacio Cambeiro (CC BY 4.0)",
        "pizza-anchoas" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "pizza-fugazzeta" to "Horacio Cambeiro (CC BY 3.0)",
        "pizza-palmitos" to "Horacio Cambeiro (CC BY-SA 3.0), mhoenig (CC BY-SA 3.0)",
        "pizza-anana" to "Elsie Hui (CC BY 2.0)",
        "pizza-roquefort" to "Horacio Cambeiro (CC BY-SA 4.0)",
        "pizza-tres-quesos" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "ravioles" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "sorrentinos" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "tallarines" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "noquis" to "Horacio Cambeiro (CC BY-SA 4.0)",
        "sandwich-milanesa" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "hamburguesa" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "carlitos" to "Horacio Cambeiro (CC BY 3.0), Tarasna0922 (CC BY-SA 4.0)",
        "juanacho" to "24 WA GN 24 (CC BY-SA 3.0)",
        "empanada" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "picada-caliente" to "Krista (CC BY 2.0), Tamorlan (CC BY 3.0), Horacio Cambeiro (CC BY-SA 3.0)",
        "picada-fria" to "Missvain (CC BY 4.0)",
        "rabas" to "Tamorlan (CC BY 3.0)",
        "bastones-muzzarella" to "Famartin (CC BY-SA 4.0)",
        "crocante-pollo" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "papas-fritas" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "papas-cheddar" to "Krista (CC BY 2.0)",
        "ensalada-tres" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "ensalada-completa" to "Heather Cowper (CC BY 2.0)",
        "tortilla" to "Horacio Cambeiro (CC BY-SA 4.0)",
        "omelette" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "flan" to "Horacio Cambeiro (CC BY 3.0)",
        "budin-pan" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "postre-helado" to "Just a Man (CC BY 4.0), Tarasna0922 (CC BY-SA 4.0)",
        "bocha-helado" to "star5112 (CC BY-SA 2.0)",
        "queso-dulce" to "Horacio Cambeiro (CC BY-SA 3.0)",
        "frutillas-crema" to "Friviere (CC BY-SA 3.0)",
        "panqueques" to "Микола Василечко (CC BY-SA 4.0)",
        "don-pedro" to "Juan Emilio Prades Bel (CC BY-SA 4.0)",
        "gaseosa" to "Loupeznik (CC BY-SA 3.0)",
        "agua-saborizada" to "Tony Webster (CC BY 2.0)",
        "agua-mineral" to "Philsacor (CC0)",
        "brahma-litro" to "Rjh1962 (CC BY-SA 3.0)",
        "stella-litro" to "Rjh1962 (CC BY-SA 3.0)",
        "brahma-lata" to "Rjh1962 (CC BY-SA 3.0)",
        "quilmes-negra-lata" to "Matthew Trevithick (CC BY-SA 3.0)",
        "imperial-lata" to "misterkong (CC BY-SA 3.0)",
        "vino-casa" to "Davide Restivo (CC BY-SA 2.0)",
        "vino-moras" to "Angelus (CC BY-SA 3.0)",
        "vino-alma-mora" to "Angelus (CC BY-SA 3.0)",
        "vino-alma-mora-reserva" to "Angelus (CC BY-SA 3.0)",
        "vino-dada" to "Angelus (CC BY-SA 3.0)",
        "vino-arboles" to "Angelus (CC BY-SA 3.0)",
        "vino-rutini" to "Angelus (CC BY-SA 3.0)",
        "vino-dv-catena" to "Angelus (CC BY-SA 3.0)",
        "vino-trumpeter" to "Angelus (CC BY-SA 3.0)",
        "vino-santa-julia" to "Lirons1234 (CC BY-SA 4.0)",
        "vino-dilema" to "Lirons1234 (CC BY-SA 4.0)",
    )
