package app.minilove.android.feature.pairing

import android.annotation.SuppressLint
import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import app.minilove.android.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/** Signs in with Google. Returns null on success or when the person cancelled, otherwise what to tell them. */
@SuppressLint("DiscouragedApi") // The ID exists only in builds that have google-services.json.
suspend fun signInWithGoogle(activity: Activity): Int? {
    val id = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
    if (id == 0) return R.string.sign_in_failed
    return try {
        val option = GetSignInWithGoogleOption.Builder(activity.getString(id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return R.string.sign_in_failed
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        null
    } catch (_: GetCredentialCancellationException) {
        null
    } catch (_: NoCredentialException) {
        R.string.sign_in_no_account
    } catch (_: GetCredentialException) {
        R.string.sign_in_failed
    } catch (_: FirebaseException) {
        R.string.problem_offline
    }
}
