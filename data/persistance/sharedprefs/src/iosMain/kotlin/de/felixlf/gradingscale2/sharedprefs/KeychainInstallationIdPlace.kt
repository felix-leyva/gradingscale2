package de.felixlf.gradingscale2.sharedprefs

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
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
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecDuplicateItem
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * In the Keychain, because every folder of the app can be in a backup. "ThisDeviceOnly" keeps the item off another iPhone.
 * Before the first unlock after a restart the system answers with an error, not with "not found".
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class KeychainInstallationIdPlace : InstallationIdPlace {
    override suspend fun read(): String? = withContext(Dispatchers.Default) {
        memScoped {
            val found = alloc<CFTypeRefVar>()
            val status = withItem({ add(kSecReturnData, kCFBooleanTrue) }) { SecItemCopyMatching(it, found.ptr) }
            if (status == errSecItemNotFound) return@memScoped null
            check(status == errSecSuccess) { "The Keychain cannot be read: $status" }
            // Empty text is replaced by the caller, so data that is no text needs no case of its own
            (CFBridgingRelease(found.value) as? NSData)?.let { NSString.create(it, NSUTF8StringEncoding) }?.toString().orEmpty()
        }
    }

    override suspend fun create(id: String) = withContext(Dispatchers.Default) {
        val status = add(id)
        check(status == errSecSuccess || status == errSecDuplicateItem) { "The Keychain cannot be written: $status" }
    }

    /** Deleted first, because adding an item that is there fails. */
    override suspend fun replace(id: String) = withContext(Dispatchers.Default) {
        withItem { SecItemDelete(it) }
        val status = add(id)
        check(status == errSecSuccess) { "The Keychain cannot be written: $status" }
    }

    private fun add(id: String): Int {
        val data = CFBridgingRetain(NSString.create(string = id).dataUsingEncoding(NSUTF8StringEncoding))
        val status = withItem({
            add(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            add(kSecValueData, data)
        }) { SecItemAdd(it, null) }
        data?.let(::CFRelease)
        return status
    }

    /** The dictionary keeps what is added to it, so what was retained for it is released here. */
    private fun withItem(extras: CFMutableDictionaryRef.() -> Unit = {}, call: (CFMutableDictionaryRef) -> Int): Int {
        val service = CFBridgingRetain(SERVICE)
        val account = CFBridgingRetain(ACCOUNT)
        val item = checkNotNull(
            CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr),
        )
        item.add(kSecClass, kSecClassGenericPassword)
        item.add(kSecAttrService, service)
        item.add(kSecAttrAccount, account)
        item.extras()
        return call(item).also { listOfNotNull(item, service, account).forEach(::CFRelease) }
    }

    private fun CFMutableDictionaryRef.add(key: CFStringRef?, value: CFTypeRef?) = CFDictionaryAddValue(this, key, value)

    private companion object {
        const val SERVICE = "de.felixlf.gradingscale2.installation"
        const val ACCOUNT = "installation-id"
    }
}
