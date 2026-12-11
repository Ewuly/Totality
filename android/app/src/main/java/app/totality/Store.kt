package app.totality

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await

/**
 * The one source of truth on the phone, shared by the app screens and the
 * accessibility service (same process). Same Firestore document as the web and
 * the Mac: users/{uid} { session: {...}, allow: { androidPackages: [...] } }.
 */
object Store {
    data class Snapshot(
        val uid: String? = null,
        val email: String? = null,
        val session: Session? = null,
        val allowedPackages: List<String> = emptyList(),
        /** Sites that stay reachable during a session (allow.domains). */
        val domains: List<String> = emptyList(),
        val error: String? = null,
    )

    private const val TAG = "Totality"
    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = _state.asStateFlow()

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private var started = false

    /** Called once from [TotalityApplication]. */
    fun start() {
        if (started) return
        started = true
        auth.addAuthStateListener { a ->
            val user = a.currentUser
            listener?.remove()
            listener = null
            _state.value = Snapshot(uid = user?.uid, email = user?.email)
            if (user != null) watch(user.uid)
        }
    }

    // Firestore keeps a local cache, so a running session keeps blocking offline
    // and after a reboot, and its end time is known from the start.
    private fun watch(uid: String) {
        listener = userDoc(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w(TAG, "listen failed", error)
                _state.update { it.copy(error = error.localizedMessage) }
                return@addSnapshotListener
            }
            _state.update {
                it.copy(
                    session = snap?.let(::parseSession),
                    allowedPackages = snap?.let { d -> parseList(d, "allow.androidPackages") }.orEmpty(),
                    domains = snap?.let { d -> parseList(d, "allow.domains") }.orEmpty(),
                )
            }
        }
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // ---- Auth ----------------------------------------------------------------

    /** Google sign-in with Credential Manager, then Firebase. Throws on failure or cancel. */
    suspend fun signIn(activity: Activity) {
        val webClientId = activity.getString(R.string.default_web_client_id)
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type"
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    fun signOut() {
        if (isActive()) return
        auth.signOut()
    }

    // ---- Session -------------------------------------------------------------

    fun isActive(): Boolean = SessionState.of(_state.value.session) is SessionState.Active

    // Writes apply locally at once (the listener fires immediately) and sync later,
    // so nothing here waits for the server. Only failures are reported.

    fun start(minutes: Int) {
        val uid = _state.value.uid ?: return
        if (!Durations.isValid(minutes) || isActive()) return
        val session = mapOf(
            "startedAt" to FieldValue.serverTimestamp(),
            "durationMin" to minutes,
            "startedFrom" to "android",
            "endedAt" to null,
        )
        userDoc(uid).set(mapOf("session" to session), SetOptions.merge()).addOnFailureListener(::report)
    }

    fun endEarly() {
        val uid = _state.value.uid ?: return
        if (!isActive()) return
        userDoc(uid).update("session.endedAt", FieldValue.serverTimestamp()).addOnFailureListener(::report)
    }

    /** Only accepted between sessions (the rules lock the allow-list during one). */
    fun setAllowed(packages: List<String>) {
        val uid = _state.value.uid ?: return
        if (isActive()) return
        userDoc(uid).set(mapOf("allow" to mapOf("androidPackages" to packages)), SetOptions.merge())
            .addOnFailureListener(::report)
    }

    /** Same lock as the app list: only between sessions. */
    fun setDomains(domains: List<String>) {
        val uid = _state.value.uid ?: return
        if (isActive()) return
        userDoc(uid).set(mapOf("allow" to mapOf("domains" to Sites.cleanDomains(domains))), SetOptions.merge())
            .addOnFailureListener(::report)
    }

    /** Project id, for the block page on this project's website. */
    val projectId: String? get() = runCatching { com.google.firebase.FirebaseApp.getInstance().options.projectId }.getOrNull()

    fun clearError() = _state.update { it.copy(error = null) }

    private fun report(e: Exception) {
        Log.w(TAG, "write failed", e)
        _state.update { it.copy(error = e.localizedMessage) }
    }

    // ---- Parsing -------------------------------------------------------------

    private fun parseSession(snap: DocumentSnapshot): Session? {
        // ESTIMATE fills a pending serverTimestamp() with the local clock,
        // so a session started here shows up instantly.
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val startedAt = snap.getTimestamp("session.startedAt", est) ?: return null
        val duration = snap.getLong("session.durationMin") ?: return null
        return Session(
            startedAt = startedAt.toInstant(),
            durationMin = duration.toInt(),
            startedFrom = snap.getString("session.startedFrom") ?: "web",
            endedAt = snap.getTimestamp("session.endedAt", est)?.toInstant(),
        )
    }

    private fun parseList(snap: DocumentSnapshot, field: String): List<String> =
        (snap.get(field) as? List<*>)?.filterIsInstance<String>().orEmpty()
}
