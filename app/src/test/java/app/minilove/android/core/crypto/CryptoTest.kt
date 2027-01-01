package app.minilove.android.core.crypto

import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CryptoTest {
    private val key = CoupleKey.generate()
    private val place = PayloadContext("couple", "messages", "m1", "alex")
    private val text = "Miss you ❤️".encodeToByteArray()

    private fun refused(action: () -> Unit) {
        assertThrows(GeneralSecurityException::class.java) { action() }
    }

    @Test
    fun aMessageComesBackUnchangedAndIsUnreadableInBetween() {
        val cipher = key.encrypt(text, place)
        assertFalse(cipher.decodeToString().contains("Miss"))
        assertArrayEquals(text, key.decrypt(cipher, place))
        assertArrayEquals(text, CoupleKey.import(key.export()).decrypt(cipher, place))
    }

    @Test
    fun aChangedMovedOrForeignMessageIsRefused() {
        val cipher = key.encrypt(text, place)
        refused { key.decrypt(cipher.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }, place) }
        refused { CoupleKey.generate().decrypt(cipher, place) }
        for (other in listOf(
            place.copy(documentId = "m2"), place.copy(author = "sam"),
            place.copy(coupleId = "x"), place.copy(collection = "memories"),
        )) refused { key.decrypt(cipher, other) }
    }

    @Test
    fun pairingGivesBothPhonesTheSameKey() {
        val invite = Invite.create("alex")
        val scanned = Invite.find("Join me on Mini Love: $invite\nSee you!")!!
        val keys = JoiningKeys.generate()

        val claim = invite.openClaim("sam", scanned.makeClaim("sam", "Sam", keys))
        assertEquals("Sam", claim.name)
        val received = scanned.openGrant("sam", invite.makeGrant(claim, key), JoiningKeys.import(keys.export()))

        assertArrayEquals(text, received.decrypt(key.encrypt(text, place), place))
    }

    @Test
    fun aClaimNeedsTheSecretAndTheRightAccount() {
        val invite = Invite.create("alex")
        val guessed = Invite.find(invite.toString().dropLast(43) + "A".repeat(43))!!
        refused { invite.openClaim("mallory", guessed.makeClaim("mallory", "Sam", JoiningKeys.generate())) }
        refused { invite.openClaim("mallory", invite.makeClaim("sam", "Sam", JoiningKeys.generate())) }
    }

    @Test
    fun aGrantOpensOnlyForTheJoinersOwnKeys() {
        val invite = Invite.create("alex")
        val keys = JoiningKeys.generate()
        val grant = invite.makeGrant(invite.openClaim("sam", invite.makeClaim("sam", "Sam", keys)), key)
        refused { invite.openGrant("sam", grant, JoiningKeys.generate()) }
        refused { Invite.create("alex").openGrant("sam", grant, keys) }
        refused { invite.openGrant("mallory", grant, keys) }
    }

    @Test
    fun brokenInvitesAreNotAccepted() {
        val text = Invite.create("alex").toString()
        assertNotNull(Invite.find(text))
        for (bad in listOf("", "hello", text.dropLast(1), text + "x", "https://example.com/pair")) assertNull(Invite.find(bad))
    }
}
