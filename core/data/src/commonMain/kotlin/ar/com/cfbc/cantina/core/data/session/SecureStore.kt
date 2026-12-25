package ar.com.cfbc.cantina.core.data.session

/** MOD-5: guarda un texto cifrado. Keystore en Android y Keychain en iOS. */
internal interface SecureStore {
    /** `null` si no hay nada o no se puede descifrar. */
    fun read(): String?

    fun write(value: String?)
}
