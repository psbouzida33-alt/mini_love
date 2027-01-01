package app.minilove.android.core.crypto

import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.subtle.Hkdf
import com.google.crypto.tink.subtle.XChaCha20Poly1305
import java.security.SecureRandom
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the QR code or link carries. Whoever holds it can ask to join, so it expires quickly. */
@Serializable
class Invite(val coupleId: String, val inviterId: String, private val secret: String) {
    override fun toString() = "$PREFIX$coupleId/$inviterId/$secret"

    private fun aead(step: String) =
        XChaCha20Poly1305(Hkdf.computeHkdf("HMACSHA256", secret.decode(), null, "minilove-$step".encodeToByteArray(), 32))

    private fun aad(joinerId: String) = "v1|$coupleId|$inviterId|$joinerId".encodeToByteArray()

    /** Joiner: proves knowledge of the secret and hands over a public key. The server can read neither. */
    fun makeClaim(joinerId: String, name: String, keys: JoiningKeys): ByteArray {
        val content = Json.encodeToString(ClaimContent(name, keys.publicKey().encode()))
        return aead("claim").encrypt(content.encodeToByteArray(), aad(joinerId))
    }

    /** Inviter: throws unless the claim was made with this invite's secret, by this account. */
    fun openClaim(joinerId: String, claim: ByteArray): Claim {
        val content = Json.decodeFromString<ClaimContent>(aead("claim").decrypt(claim, aad(joinerId)).decodeToString())
        return Claim(joinerId, content.name, content.publicKey.decode())
    }

    /** Inviter: seals the couple key twice, to the joiner's key pair and with the invite's secret. */
    fun makeGrant(claim: Claim, coupleKey: CoupleKey): ByteArray {
        val sealed = TinkProtoKeysetFormat.parseKeysetWithoutSecret(claim.publicKey)
            .getPrimitive(RegistryConfiguration.get(), HybridEncrypt::class.java)
            .encrypt(coupleKey.export(), aad(claim.joinerId))
        return aead("grant").encrypt(sealed, aad(claim.joinerId))
    }

    /** Joiner: throws unless the grant came from the person who made the invite. */
    fun openGrant(joinerId: String, grant: ByteArray, keys: JoiningKeys): CoupleKey =
        CoupleKey.import(keys.open(aead("grant").decrypt(grant, aad(joinerId)), aad(joinerId)))

    companion object {
        private const val PREFIX = "minilove://pair/"
        private val pattern = Regex("minilove://pair/([A-Za-z0-9_-]{20,64})/([A-Za-z0-9_-]{1,128})/([A-Za-z0-9_-]{43})(?![A-Za-z0-9_-])")

        init {
            HybridConfig.register()
        }

        fun create(inviterId: String) = Invite(randomText(18), inviterId, randomText(32))

        /** Finds an invite inside any pasted text. */
        fun find(text: String): Invite? =
            pattern.find(text)?.destructured?.let { (couple, inviter, secret) -> Invite(couple, inviter, secret) }
    }
}

class Claim(val joinerId: String, val name: String, internal val publicKey: ByteArray)

@Serializable
private class ClaimContent(val name: String, val publicKey: String)

/** The joiner's one-time key pair. Deleted once the couple key has arrived. */
class JoiningKeys private constructor(private val handle: KeysetHandle) {
    internal fun publicKey(): ByteArray = TinkProtoKeysetFormat.serializeKeysetWithoutSecret(handle.publicKeysetHandle)

    internal fun open(sealed: ByteArray, context: ByteArray): ByteArray =
        handle.getPrimitive(RegistryConfiguration.get(), HybridDecrypt::class.java).decrypt(sealed, context)

    fun export(): ByteArray = TinkProtoKeysetFormat.serializeKeyset(handle, InsecureSecretKeyAccess.get())

    companion object {
        init {
            HybridConfig.register()
        }

        fun generate() =
            JoiningKeys(KeysetHandle.generateNew(KeyTemplates.get("DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM")))

        fun import(bytes: ByteArray) = JoiningKeys(TinkProtoKeysetFormat.parseKeyset(bytes, InsecureSecretKeyAccess.get()))
    }
}

private fun randomText(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes).encode()
internal fun ByteArray.encode(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)
internal fun String.decode(): ByteArray = Base64.getUrlDecoder().decode(this)
