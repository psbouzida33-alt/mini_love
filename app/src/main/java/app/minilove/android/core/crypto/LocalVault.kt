package app.minilove.android.core.crypto

import android.content.Context
import android.util.AtomicFile
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton

/** Encrypted files on this phone. Their key is locked by the phone's own secure hardware. */
interface LocalVault {
    fun read(name: String): ByteArray?
    fun write(name: String, content: ByteArray)
    fun delete(name: String)
    fun clear()
}

@Singleton
class KeystoreVault @Inject constructor(@param:ApplicationContext private val context: Context) : LocalVault {
    private val folder = File(context.filesDir, "vault")
    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, "vault_keyset", "vault_key")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://minilove_vault")
            .build().keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    /** Null if the file is missing or no longer readable, for example after the phone's keys were reset. */
    override fun read(name: String): ByteArray? = try {
        aead.decrypt(AtomicFile(File(folder, name)).readFully(), name.encodeToByteArray())
    } catch (_: IOException) {
        null
    } catch (_: GeneralSecurityException) {
        null
    }

    override fun write(name: String, content: ByteArray) {
        folder.mkdirs()
        val file = AtomicFile(File(folder, name))
        val output = file.startWrite()
        try {
            output.write(aead.encrypt(content, name.encodeToByteArray()))
            file.finishWrite(output)
        } catch (e: IOException) {
            file.failWrite(output)
            throw e
        }
    }

    override fun delete(name: String) = AtomicFile(File(folder, name)).delete()

    override fun clear() {
        folder.deleteRecursively()
    }
}
