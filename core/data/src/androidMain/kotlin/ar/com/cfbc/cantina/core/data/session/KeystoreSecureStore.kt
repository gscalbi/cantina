package ar.com.cfbc.cantina.core.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private object KeystoreSpec {
    const val PROVIDER = "AndroidKeyStore"
    const val KEY_ALIAS = "session"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val PREFERENCES_NAME = "session"
    const val KEY = "session"
}

/**
 * Cifra con AES-GCM y una clave del Android Keystore, que no sale del teléfono. Lo cifrado va en preferencias: si
 * vuelve de una copia de seguridad en otro teléfono, la clave no está y la sesión se descarta.
 */
internal class KeystoreSecureStore(
    context: Context,
) : SecureStore {
    private val preferences = context.getSharedPreferences(KeystoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): String? {
        val stored = preferences.getString(KeystoreSpec.KEY, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(KeystoreSpec.TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(KeystoreSpec.TAG_BITS, bytes, 0, KeystoreSpec.IV_BYTES),
            )
            cipher
                .doFinal(bytes, KeystoreSpec.IV_BYTES, bytes.size - KeystoreSpec.IV_BYTES)
                .decodeToString()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    override fun write(value: String?) {
        val encrypted =
            value?.let {
                try {
                    val cipher = Cipher.getInstance(KeystoreSpec.TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, key())
                    Base64.encodeToString(cipher.iv + cipher.doFinal(it.encodeToByteArray()), Base64.NO_WRAP)
                } catch (_: GeneralSecurityException) {
                    // Sin cifrar no se guarda: la sesión dura hasta que se cierre la app.
                    null
                }
            }
        val editor = preferences.edit()
        if (encrypted == null) editor.remove(KeystoreSpec.KEY) else editor.putString(KeystoreSpec.KEY, encrypted)
        // `commit` espera al disco: la renovación es de un solo uso y perder la nueva cierra la sesión.
        editor.commit()
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KeystoreSpec.PROVIDER).apply { load(null) }
        (keyStore.getKey(KeystoreSpec.KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KeystoreSpec.PROVIDER)
        generator.init(
            KeyGenParameterSpec
                .Builder(KeystoreSpec.KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }
}
