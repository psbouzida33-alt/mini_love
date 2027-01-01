package app.minilove.android.data

import app.minilove.android.core.crypto.Claim
import app.minilove.android.core.crypto.CoupleKey
import app.minilove.android.core.crypto.Invite
import app.minilove.android.core.crypto.JoiningKeys
import app.minilove.android.core.crypto.LocalVault
import app.minilove.android.core.crypto.decode
import app.minilove.android.core.crypto.encode
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable

/** What this phone remembers about the account and its pairing. Stored encrypted. */
@Serializable
data class Session(
    val uid: String,
    val name: String = "",
    val invite: Invite? = null,
    val inviteExpiresAt: Long = 0,
    val joining: Invite? = null,
    val joiningKeys: String? = null,
    val coupleId: String? = null,
    val partnerId: String? = null,
    val partnerName: String = "",
    val coupleKey: String? = null,
    val ended: Boolean = false,
)

enum class PairingProblem { OFFLINE, NOT_AN_INVITE, OWN_INVITE, INVITE_GONE, REFUSED, UNSAFE }

sealed interface PairingState {
    data object Loading : PairingState
    data object SignedOut : PairingState
    data object NeedsName : PairingState
    data class Unpaired(val name: String, val busy: Boolean = false, val problem: PairingProblem? = null) : PairingState
    data class Inviting(val link: String, val expiresAt: Long) : PairingState
    data class ConfirmPartner(val name: String, val busy: Boolean = false, val problem: PairingProblem? = null) : PairingState
    data object WaitingForInviter : PairingState
    /** The account has a couple, but its key was on another installation. */
    data class KeyMissing(val coupleId: String, val problem: PairingProblem? = null) : PairingState
    data object Ended : PairingState
    data class Paired(val session: Session) : PairingState
}

/** Runs the protocol in ARCHITECTURE 3.2. Firestore rules guarantee that no third person gets in. */
@Singleton
class PairingRepository internal constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val vault: LocalVault,
    private val scope: CoroutineScope,
) {
    @Inject constructor(auth: FirebaseAuth, firestore: FirebaseFirestore, vault: LocalVault) :
        this(auth, firestore, vault, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private val _state = MutableStateFlow<PairingState>(PairingState.Loading)
    val state: StateFlow<PairingState> = _state.asStateFlow()

    private val lock = Mutex()
    private var session: Session? = null
    private var watcher: Job? = null
    private var claim: Claim? = null

    init {
        auth.addAuthStateListener { current -> scope.launch { lock.withLock { onAccount(current.currentUser?.uid) } } }
    }

    private suspend fun onAccount(uid: String?) {
        if (uid == null) {
            watcher?.cancel()
            session = null
            _state.value = PairingState.SignedOut
            return
        }
        if (session?.uid == uid) return
        val saved = vault.read(SESSION)?.let {
            runCatching { payloadJson.decodeFromString<Session>(it.decodeToString()) }.getOrNull()
        }
        if (saved != null && saved.uid != uid) vault.clear() // Another person's chat must not stay behind.
        session = saved?.takeIf { it.uid == uid } ?: Session(uid)
        resume()
    }

    private fun save(next: Session) {
        session = next
        vault.write(SESSION, payloadJson.encodeToString(next).encodeToByteArray())
    }

    private fun couple(id: String) = firestore.collection("couples").document(id)
    private fun me(s: Session) = firestore.collection("users").document(s.uid)

    /** Shows the screen that fits the saved session and listens for the partner's next step. */
    private suspend fun resume(problem: PairingProblem? = null) {
        val s = session ?: return
        watcher?.cancel()
        claim = null
        when {
            s.ended -> _state.value = PairingState.Ended
            s.coupleKey != null -> {
                _state.value = PairingState.Paired(s)
                watch(s.coupleId!!) { doc -> if (!doc.exists() || doc.getString("status") == "ENDED") end(s) }
            }
            s.name.isEmpty() -> _state.value = PairingState.NeedsName
            s.invite != null && s.inviteExpiresAt > System.currentTimeMillis() -> {
                _state.value = PairingState.Inviting(s.invite.toString(), s.inviteExpiresAt)
                watch(s.invite.coupleId, until = s.inviteExpiresAt) { onInviteChanged(s, it) }
            }
            s.joining != null -> {
                _state.value = PairingState.WaitingForInviter
                watch(s.joining.coupleId) { onJoinChanged(s, it) }
            }
            else -> {
                if (s.invite != null) save(s.copy(invite = null))
                _state.value = PairingState.Unpaired(s.name, problem = problem)
                if (problem == null) scope.launch { lock.withLock { findOldCouple(s) } }
            }
        }
    }

    private suspend fun findOldCouple(s: Session) {
        if (session != s) return
        val id = runCatching { withTimeout(TIMEOUT) { me(s).get(Source.SERVER).await() }.getString("coupleId") }.getOrNull() ?: return
        val active = runCatching { withTimeout(TIMEOUT) { couple(id).get(Source.SERVER).await() } }.getOrNull()?.getString("status") == "ACTIVE"
        if (active && session == s) _state.value = PairingState.KeyMissing(id)
    }

    private fun watch(id: String, until: Long? = null, onChange: suspend (DocumentSnapshot) -> Unit) {
        watcher = scope.launch {
            if (until != null) launch {
                delay(until - System.currentTimeMillis())
                lock.withLock { withdraw(PairingProblem.INVITE_GONE) }
            }
            while (true) {
                try {
                    couple(id).snapshots().collect { doc ->
                        if (!doc.metadata.isFromCache && !doc.metadata.hasPendingWrites()) lock.withLock { onChange(doc) }
                    }
                } catch (_: FirebaseFirestoreException) {
                    delay(5000)
                }
            }
        }
    }

    suspend fun setName(name: String): Unit = lock.withLock {
        save((session ?: return).copy(name = name.trim()))
        resume()
    }

    suspend fun createInvite() = attempt { s ->
        val invite = Invite.create(s.uid)
        val expires = System.currentTimeMillis() + INVITE_LIFE_MS
        val invitation = mapOf(
            "inviterId" to s.uid, "claimerId" to null, "memberIds" to listOf(s.uid), "status" to "WAITING",
            "claim" to null, "grant" to null,
            "createdAt" to FieldValue.serverTimestamp(), "expiresAt" to Timestamp(java.util.Date(expires)),
        )
        firestore.runTransaction { it.set(couple(invite.coupleId), invitation) }.await()
        save(s.copy(invite = invite, inviteExpiresAt = expires))
        resume()
    }

    private suspend fun onInviteChanged(s: Session, doc: DocumentSnapshot) {
        if (!doc.exists()) return
        if (doc.getString("status") != "CLAIMED" || claim != null) return
        try {
            claim = s.invite!!.openClaim(doc.getString("claimerId")!!, doc.getBlob("claim")!!.toBytes())
            _state.value = PairingState.ConfirmPartner(claim!!.name)
        } catch (_: GeneralSecurityException) {
            withdraw(PairingProblem.UNSAFE) // Someone answered without knowing the invite's secret.
        }
    }

    suspend fun confirmPartner() {
        lock.withLock {
            val s = session ?: return
            val partner = claim ?: return
            _state.value = PairingState.ConfirmPartner(partner.name, busy = true)
            val key = CoupleKey.generate()
            val invite = s.invite!!
            try {
                val grant = Blob.fromBytes(invite.makeGrant(partner, key))
                withTimeout(TIMEOUT) {
                    firestore.runTransaction {
                        it.update(couple(invite.coupleId), mapOf(
                            "status" to "ACTIVE", "memberIds" to listOf(s.uid, partner.joinerId), "grant" to grant,
                        ))
                        it.set(me(s), mapOf("coupleId" to invite.coupleId))
                    }.await()
                }
                save(Session(s.uid, s.name, coupleId = invite.coupleId, partnerId = partner.joinerId, partnerName = partner.name, coupleKey = key.export().encode()))
                resume()
            } catch (e: Exception) {
                rethrowCancellation(e)
                _state.value = PairingState.ConfirmPartner(partner.name, problem = problemOf(e))
            }
        }
    }

    /** Cancels an invite, or refuses the person who answered it. */
    suspend fun cancelInvite() = lock.withLock { withdraw(null) }

    private suspend fun withdraw(problem: PairingProblem?) {
        val s = session ?: return
        val invite = s.invite ?: return
        save(s.copy(invite = null))
        scope.launch { runCatching { couple(invite.coupleId).delete().await() } }
        resume(problem)
    }

    suspend fun join(text: String) {
        val invite = Invite.find(text)
        lock.withLock {
            val s = session ?: return
            if (invite == null || invite.inviterId == s.uid) {
                _state.value = PairingState.Unpaired(s.name, problem = if (invite == null) PairingProblem.NOT_AN_INVITE else PairingProblem.OWN_INVITE)
                return
            }
        }
        attempt { s ->
            val keys = JoiningKeys.generate()
            val answer = Blob.fromBytes(invite!!.makeClaim(s.uid, s.name, keys))
            firestore.runTransaction {
                if (it.get(couple(invite.coupleId)).getString("status") != "WAITING") throw InviteGone()
                it.update(couple(invite.coupleId), mapOf("status" to "CLAIMED", "claimerId" to s.uid, "claim" to answer))
            }.await()
            save(s.copy(joining = invite, joiningKeys = keys.export().encode()))
            resume()
        }
    }

    private suspend fun onJoinChanged(s: Session, doc: DocumentSnapshot) {
        val invite = s.joining!!
        val expired = (doc.getTimestamp("expiresAt")?.toDate()?.time ?: 0) < System.currentTimeMillis()
        when {
            doc.getString("status") == "ACTIVE" -> try {
                val key = invite.openGrant(s.uid, doc.getBlob("grant")!!.toBytes(), JoiningKeys.import(s.joiningKeys!!.decode()))
                save(Session(s.uid, s.name, coupleId = invite.coupleId, partnerId = invite.inviterId, coupleKey = key.export().encode()))
                scope.launch { runCatching { me(s).set(mapOf("coupleId" to invite.coupleId)).await() } }
                resume()
            } catch (_: GeneralSecurityException) {
                stopJoining(s, PairingProblem.UNSAFE)
            }
            !doc.exists() || expired -> stopJoining(s, PairingProblem.REFUSED)
        }
    }

    private suspend fun stopJoining(s: Session, problem: PairingProblem?) {
        save(s.copy(joining = null, joiningKeys = null))
        resume(problem)
    }

    suspend fun cancelJoining(): Unit = lock.withLock { session?.let { stopJoining(it, null) } ?: Unit }

    /** Ends the pairing for both. The partner cannot prevent it. Returns false if there is no connection. */
    suspend fun endPairing(): Boolean = lock.withLock {
        val s = session ?: return false
        val id = s.coupleId ?: (state.value as? PairingState.KeyMissing)?.coupleId ?: return false
        try {
            withTimeout(TIMEOUT) {
                firestore.runTransaction {
                    it.update(couple(id), mapOf("status" to "ENDED"))
                    it.set(me(s), mapOf("coupleId" to null))
                }.await()
            }
        } catch (e: Exception) {
            rethrowCancellation(e)
            if (state.value is PairingState.KeyMissing) _state.value = PairingState.KeyMissing(id, problemOf(e))
            return false
        }
        startAgain(s)
        true
    }

    private fun end(s: Session) {
        if (session != s) return
        save(s.copy(ended = true))
        _state.value = PairingState.Ended
    }

    /** After the partner ended the pairing: removes this phone's copy. */
    suspend fun leaveEndedCouple(): Unit = lock.withLock {
        val s = session ?: return
        scope.launch { runCatching { me(s).set(mapOf("coupleId" to null)).await() } }
        startAgain(s)
    }

    private suspend fun startAgain(s: Session) {
        watcher?.cancel()
        // Leaving "Paired" stops the chat from saving itself, so nothing is written back after the clean-up.
        _state.value = PairingState.Loading
        delay(400)
        vault.clear()
        save(Session(s.uid, s.name))
        resume()
    }

    private class InviteGone : Exception()

    private suspend fun attempt(action: suspend (Session) -> Unit): Unit = lock.withLock {
        val s = session ?: return
        _state.value = PairingState.Unpaired(s.name, busy = true)
        try {
            withTimeout(TIMEOUT) { action(s) }
        } catch (e: Exception) {
            rethrowCancellation(e)
            _state.value = PairingState.Unpaired(s.name, problem = problemOf(e))
        }
    }

    private fun problemOf(e: Exception) = when {
        e is InviteGone || e.cause is InviteGone -> PairingProblem.INVITE_GONE
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> PairingProblem.INVITE_GONE
        else -> PairingProblem.OFFLINE
    }

    private fun rethrowCancellation(e: Exception) {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
    }

    private companion object {
        const val SESSION = "session"
        const val INVITE_LIFE_MS = 30 * 60_000L
        const val TIMEOUT = 20_000L
    }
}
