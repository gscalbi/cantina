package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

/** Los lugares de una dirección. [label] es lo que se guarda en el servidor. */
enum class AddressPlace(
    val label: String,
) {
    HOME("Casa"),
    WORK("Trabajo"),
    OTHER("Otra"),
    ;

    companion object {
        fun of(label: String): AddressPlace = entries.find { it.label == label } ?: OTHER
    }
}
