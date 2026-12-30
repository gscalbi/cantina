package ar.com.cfbc.cantina.server.game

import java.sql.ResultSet

/** El nombre de quien juega, de las columnas `first_name` y `last_name`. */
internal fun ResultSet.publicName(): String? = publicName(getString("first_name"), getString("last_name"))

/**
 * El nombre de pila, para mostrar a cualquiera. Google a veces manda solo el nombre completo, que se guarda en
 * [firstName]: si puede traer el apellido, `null`. También si alguno trae números o una arroba: la persona
 * escribe lo que quiere y puede ser un teléfono o un correo.
 */
internal fun publicName(
    firstName: String?,
    lastName: String?,
): String? =
    firstName?.takeUnless { name ->
        when {
            name.hasContactData() || lastName.orEmpty().hasContactData() -> true
            lastName == null -> name.any { it.isWhitespace() }
            else -> Regex("""(?U)\b${Regex.escape(lastName)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(name)
        }
    }

private fun String.hasContactData() = any { it.isDigit() || it == '@' }

/** `Martín G.`, o solo el nombre de pila si no hay apellido. `null` en los mismos casos que [publicName]. */
internal fun nameWithInitial(
    firstName: String?,
    lastName: String?,
): String? =
    publicName(firstName, lastName)?.let { name ->
        lastName?.let { "$name ${it.first().uppercase()}." } ?: name
    }

/** `Martín Gómez`. `null` en los mismos casos que [publicName]. */
internal fun fullName(
    firstName: String?,
    lastName: String?,
): String? = publicName(firstName, lastName)?.let { listOfNotNull(it, lastName).joinToString(" ") }
