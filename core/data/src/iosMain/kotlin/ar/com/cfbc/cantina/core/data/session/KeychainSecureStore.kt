@file:OptIn(ExperimentalForeignApi::class)

package ar.com.cfbc.cantina.core.data.session

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.posix.memcpy

private object KeychainSpec {
    const val SERVICE = "ar.com.cfbc.cantina"
    const val ACCOUNT = "session"
}

/** Keychain de iOS: cifrado por el sistema y solo en este teléfono, sin pasar a copias de seguridad. */
internal class KeychainSecureStore : SecureStore {
    override fun read(): String? =
        memScoped {
            val result = alloc<CFTypeRefVar>()
            val status =
                withQuery(kSecReturnData to kCFBooleanTrue, kSecMatchLimit to kSecMatchLimitOne) {
                    SecItemCopyMatching(it, result.ptr)
                }
            if (status != errSecSuccess) return null
            (CFBridgingRelease(result.value) as? NSData)?.toByteArray()?.decodeToString()
        }

    override fun write(value: String?) {
        withQuery { SecItemDelete(it) }
        if (value == null) return
        val data = CFBridgingRetain(value.encodeToByteArray().toNSData())
        withQuery(kSecValueData to data, kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly) {
            SecItemAdd(it, null)
        }
        CFRelease(data)
    }
}

/** Arma la consulta del ítem de la sesión con [extra], la usa en [block] y la libera. */
private inline fun <T> withQuery(
    vararg extra: Pair<CFStringRef?, CFTypeRef?>,
    block: (CFDictionaryRef?) -> T,
): T {
    val service = CFBridgingRetain(KeychainSpec.SERVICE)
    val account = CFBridgingRetain(KeychainSpec.ACCOUNT)
    val query =
        CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
    CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
    CFDictionaryAddValue(query, kSecAttrService, service)
    CFDictionaryAddValue(query, kSecAttrAccount, account)
    extra.forEach { (key, value) -> CFDictionaryAddValue(query, key, value) }
    return try {
        block(query)
    } finally {
        CFRelease(query)
        CFRelease(service)
        CFRelease(account)
    }
}

private fun ByteArray.toNSData(): NSData = usePinned { NSData.dataWithBytes(it.addressOf(0), size.toULong()) }

private fun NSData.toByteArray(): ByteArray =
    ByteArray(length.toInt()).also { bytes ->
        if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    }
