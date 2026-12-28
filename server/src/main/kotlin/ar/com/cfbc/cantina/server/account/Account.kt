package ar.com.cfbc.cantina.server.account

import ar.com.cfbc.cantina.server.order.isValidAddress
import ar.com.cfbc.cantina.server.order.isValidPhone
import ar.com.cfbc.cantina.server.order.isValidText

internal data class Account(
    val firstName: String?,
    val lastName: String?,
    val email: String,
    val addresses: List<SavedAddress>,
    val phones: List<SavedPhone>,
)

internal data class PersonName(
    val first: String,
    val last: String?,
)

/** Una dirección o un teléfono guardado. Si hay alguno, uno solo es el predeterminado. */
internal sealed interface SavedItem {
    /** `null` si todavía no se guardó. */
    val id: Long?
    val label: String
    val isDefault: Boolean

    /** Dos con la misma clave son el mismo, aunque estén escritos distinto. */
    val duplicateKey: String
}

internal data class SavedAddress(
    override val id: Long?,
    override val label: String,
    val street: String,
    val instructions: String?,
    override val isDefault: Boolean,
) : SavedItem {
    /** La misma calle con otras indicaciones es otra dirección. */
    override val duplicateKey get() =
        listOf(street, instructions.orEmpty()).joinToString("\n") { it.trim().lowercase().replace(Whitespace, " ") }
}

internal data class SavedPhone(
    override val id: Long?,
    override val label: String,
    val number: String,
    override val isDefault: Boolean,
) : SavedItem {
    override val duplicateKey get() = number.filter(Char::isDigit)
}

private val Whitespace = Regex("\\s+")

/** Por qué no se guardó un cambio o no se eliminó la cuenta. */
internal enum class AccountProblem {
    INVALID_NAME,
    INVALID_LABEL,
    INVALID_PHONE,
    MISSING_ADDRESS,
    INVALID_DELIVERY_INSTRUCTIONS,
    NOT_FOUND,
    DUPLICATE,
    LIMIT_REACHED,
    ORDER_IN_PROGRESS,
    REFUND_PENDING,
}

/** Los textos ya vienen sin espacios en los bordes. */
internal fun PersonName.formProblem(): AccountProblem? =
    AccountProblem.INVALID_NAME.takeIf { first.isEmpty() || !first.isValidText() || !last.isValidText() }

internal fun SavedItem.formProblem(): AccountProblem? =
    when {
        label.isEmpty() || !label.isValidText() -> AccountProblem.INVALID_LABEL
        this is SavedPhone && !isValidPhone(number) -> AccountProblem.INVALID_PHONE
        this is SavedAddress && !isValidAddress(street) -> AccountProblem.MISSING_ADDRESS
        this is SavedAddress && !instructions.isValidText() -> AccountProblem.INVALID_DELIVERY_INSTRUCTIONS
        else -> null
    }
