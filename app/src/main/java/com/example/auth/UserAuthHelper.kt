package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object UserAuthHelper {
    private const val TAG = "Auth"

    @Volatile
    private var cachedGooglePhotoUrl: String? = null

    fun currentSignedInEmail(): String? =
        runCatching { Firebase.auth.currentUser?.email }.getOrNull()

    fun currentSignedInDisplayName(): String? =
        runCatching { Firebase.auth.currentUser?.displayName?.trim()?.takeIf { it.isNotBlank() } }.getOrNull()

    fun currentSignedInPhotoUrl(): String? =
        runCatching { Firebase.auth.currentUser?.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() } }
            .getOrNull()
            ?: cachedGooglePhotoUrl

    fun isSignedIn(): Boolean =
        runCatching {
            val user = Firebase.auth.currentUser
            user != null && user.isEmailVerified
        }.getOrDefault(false)

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext?.findActivity()
        else -> null
    }

    fun authInstanceOrNull(): FirebaseAuth? =
        runCatching { Firebase.auth }.getOrNull()

    fun signInWithEmail(
        email: String,
        password: String,
        scope: CoroutineScope,
        onSuccess: (String?) -> Unit,
        onError: (errorCode: String?, message: String?) -> Unit
    ) {
        val cleanEmail = email.trim()
        scope.launch {
            try {
                val result = Firebase.auth
                    .signInWithEmailAndPassword(cleanEmail, password)
                    .await()
                val user = result.user
                if (user == null || !user.isEmailVerified) {
                    runCatching { Firebase.auth.signOut() }
                    onError(
                        "ERROR_EMAIL_NOT_VERIFIED",
                        "Please verify your email address before signing in."
                    )
                    return@launch
                }
                onSuccess(user.email ?: cleanEmail)
            } catch (e: FirebaseAuthException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Email sign-in failed [${e.errorCode}]")
                onError(e.errorCode, e.localizedMessage)
            } catch (e: FirebaseNetworkException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Email sign-in network error")
                onError("ERROR_NETWORK_REQUEST_FAILED", e.localizedMessage)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Email sign-in failed: ${e::class.java.simpleName}")
                onError(null, e.localizedMessage)
            }
        }
    }

    fun registerWithEmail(
        email: String,
        password: String,
        scope: CoroutineScope,
        onSuccess: (String?) -> Unit,
        onError: (errorCode: String?, message: String?) -> Unit
    ) {
        val cleanEmail = email.trim()
        scope.launch {
            try {
                val result = Firebase.auth
                    .createUserWithEmailAndPassword(cleanEmail, password)
                    .await()
                onSuccess(result.user?.email ?: currentSignedInEmail() ?: cleanEmail)
            } catch (e: FirebaseAuthException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Email registration failed [${e.errorCode}]")
                onError(e.errorCode, e.localizedMessage)
            } catch (e: FirebaseNetworkException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Email registration network error")
                onError("ERROR_NETWORK_REQUEST_FAILED", e.localizedMessage)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Email registration failed: ${e::class.java.simpleName}")
                onError(null, e.localizedMessage)
            }
        }
    }

    fun sendPasswordReset(
        email: String,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (errorCode: String?, message: String?) -> Unit
    ) {
        val cleanEmail = email.trim()
        scope.launch {
            try {
                Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
                onSuccess()
            } catch (e: FirebaseAuthException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Password reset failed [${e.errorCode}]")
                onError(e.errorCode, e.localizedMessage)
            } catch (e: FirebaseNetworkException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Password reset network error")
                onError("ERROR_NETWORK_REQUEST_FAILED", e.localizedMessage)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Password reset failed: ${e::class.java.simpleName}")
                onError(null, e.localizedMessage)
            }
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (String?) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val existingUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (existingUser != null) {
            if (existingUser.isEmailVerified) {
                onAuthSuccess(existingUser.email)
                return
            } else {
                runCatching { Firebase.auth.signOut() }
            }
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val pictureUri = googleCred.profilePictureUri
                    pictureUri?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
                        cachedGooglePhotoUrl = it
                    }
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                        .await()
                    val signedInUser = authResult.user
                    if (signedInUser == null || !signedInUser.isEmailVerified) {
                        runCatching { Firebase.auth.signOut() }
                        onUnauthenticated()
                        return@launch
                    }
                    if (pictureUri != null && signedInUser.photoUrl == null) {
                        runCatching {
                            signedInUser.updateProfile(
                                userProfileChangeRequest { photoUri = pictureUri }
                            ).await()
                        }
                    }
                    onAuthSuccess(signedInUser.email ?: currentSignedInEmail())
                } else {
                    onUnauthenticated()
                }
            } catch (_: NoCredentialException) {
                onUnauthenticated()
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (String?) -> Unit,
        onAuthError: (String?) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError(null)
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onAuthError(null)
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        // Force fresh interactive verification: never reuse a stale FirebaseAuth session
        cachedGooglePhotoUrl = null
        runCatching { Firebase.auth.signOut() }

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val pictureUri = googleCred.profilePictureUri
                    pictureUri?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
                        cachedGooglePhotoUrl = it
                    }
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                        .await()
                    val signedInUser = authResult.user
                    if (signedInUser == null || !signedInUser.isEmailVerified) {
                        runCatching { Firebase.auth.signOut() }
                        onAuthError("Please verify your email address before signing in.")
                        return@launch
                    }
                    if (pictureUri != null && signedInUser.photoUrl == null) {
                        runCatching {
                            signedInUser.updateProfile(
                                userProfileChangeRequest { photoUri = pictureUri }
                            ).await()
                        }
                    }
                    onAuthSuccess(signedInUser.email ?: currentSignedInEmail())
                } else {
                    onAuthError(null)
                }
            } catch (e: GetCredentialCancellationException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Google Sign-In flow cancelled or dismissed")
                onAuthCancelled()
            } catch (e: FirebaseNetworkException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Google Sign-In network error")
                onAuthError("ERROR_NETWORK_REQUEST_FAILED")
            } catch (e: NoCredentialException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "No Google credential available")
                onAuthError(e.localizedMessage)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Google Sign-In failed: ${e::class.java.simpleName}")
                onAuthError(e.localizedMessage)
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        // Sign out synchronously first so Firebase.auth.currentUser is immediately null before
        // any AuthPortalFlow LaunchedEffect or login screen runs.
        cachedGooglePhotoUrl = null
        runCatching { Firebase.auth.signOut() }
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "Failed to clear credential state: ${e::class.java.simpleName}")
                } finally {
                    cachedGooglePhotoUrl = null
                    runCatching { Firebase.auth.signOut() }
                    onSignOutComplete()
                }
            }
        }
    }
}
