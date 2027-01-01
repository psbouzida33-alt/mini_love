package app.minilove.android.core.crypto

import com.google.crypto.tink.Aead
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.aead.AeadConfig

/** Where an encrypted value belongs. The server cannot move it elsewhere without breaking it. */
data class PayloadContext(val coupleId: String, val collection: String, val documentId: String, val author: String) {
    internal fun aad() = "v1|$coupleId|$collection|$documentId|$author".encodeToByteArray()
}

/** The key that only the two phones have. */
class CoupleKey private constructor(private val handle: KeysetHandle) {
    private val aead = handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)

    fun encrypt(plain: ByteArray, context: PayloadContext): ByteArray = aead.encrypt(plain, context.aad())

    /** Throws if the value was changed, moved, or made with another key. */
    fun decrypt(cipher: ByteArray, context: PayloadContext): ByteArray = aead.decrypt(cipher, context.aad())

    /** The raw key. Only for the phone's protected storage and for the sealed pairing grant. */
    fun export(): ByteArray = TinkProtoKeysetFormat.serializeKeyset(handle, InsecureSecretKeyAccess.get())

    companion object {
        init {
            AeadConfig.register()
        }

        fun generate() = CoupleKey(KeysetHandle.generateNew(KeyTemplates.get("XCHACHA20_POLY1305")))

        fun import(bytes: ByteArray) =
            CoupleKey(TinkProtoKeysetFormat.parseKeyset(bytes, InsecureSecretKeyAccess.get()))
    }
}
