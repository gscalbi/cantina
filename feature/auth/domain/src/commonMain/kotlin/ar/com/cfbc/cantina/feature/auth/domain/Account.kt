package ar.com.cfbc.cantina.feature.auth.domain

/** Los datos que la persona guardó en su cuenta. Las listas empiezan por el predeterminado. */
data class Account(
    val firstName: String?,
    val lastName: String?,
    val email: String,
    val addresses: List<SavedContact>,
    val phones: List<SavedContact>,
) {
    fun contacts(kind: ContactKind): List<SavedContact> =
        when (kind) {
            ContactKind.ADDRESS -> addresses
            ContactKind.PHONE -> phones
        }
}

enum class ContactKind { ADDRESS, PHONE }

/**
 * Una dirección, con la calle en [value] y sus [instructions], o un teléfono, con el número en [value]. [id] es `null`
 * si todavía no se guardó.
 */
data class SavedContact(
    val id: Long?,
    val label: String,
    val value: String,
    val instructions: String?,
    val isDefault: Boolean,
)
