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
import com.example.R
import com.example.data.AdminConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

private const val AUTH_TAG = "Auth"

enum class AdminRole {
    NONE,
    PRIMARY_OWNER,
    CO_ADMIN,
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isAuthorizedAdminEmail(email: String?): Boolean =
    email != null && email.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)

fun isPrimaryAdminEmail(email: String?): Boolean = isAuthorizedAdminEmail(email)

fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

fun isValidEmailFormat(email: String): Boolean {
    val clean = normalizeEmail(email)
    return clean.length in 5..200 && Regex("^[^/\\s@]+@[^/\\s@]+\\.[^/\\s@]+$").matches(clean)
}

suspend fun resolveAdminRole(context: Context, user: FirebaseUser?): AdminRole {
    if (user == null) return AdminRole.NONE
    if (!user.isEmailVerified) {
        try {
            user.reload().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Failed to reload Firebase user verification state: ${e.message}")
        }
    }
    if (!user.isEmailVerified) return AdminRole.NONE
    val email = user.email?.let(::normalizeEmail) ?: return AdminRole.NONE
    if (isPrimaryAdminEmail(email)) return AdminRole.PRIMARY_OWNER
    return try {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        val snap = FirebaseFirestore.getInstance(dbId)
            .collection("co_admins")
            .document(email)
            .get()
            .await()
        if (snap.exists() && snap.getBoolean("active") == true) {
            AdminRole.CO_ADMIN
        } else {
            AdminRole.NONE
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Failed to verify co-admin status for $email: ${e.message}", e)
        AdminRole.NONE
    }
}

private suspend fun rejectUnauthorized(
    credentialManager: CredentialManager,
    badEmail: String,
    onUnauthorizedEmail: (String) -> Unit,
) {
    withContext(NonCancellable) {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
        } finally {
            Firebase.auth.signOut()
        }
    }
    onUnauthorizedEmail(badEmail)
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    onUnauthorizedEmail: (String) -> Unit,
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        scope.launch {
            val role = resolveAdminRole(context, existing)
            if (role != AdminRole.NONE) {
                onAuthSuccess()
            } else {
                rejectUnauthorized(
                    credentialManager = credentialManager,
                    badEmail = existing.email ?: "Unknown account",
                    onUnauthorizedEmail = onUnauthorizedEmail,
                )
            }
        }
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    // Exactly one credential option per GetCredentialRequest (API 36 responsiveness)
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
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = authResult.user
                val role = resolveAdminRole(context, user)
                if (user != null && role != AdminRole.NONE) {
                    onAuthSuccess()
                } else {
                    rejectUnauthorized(
                        credentialManager = credentialManager,
                        badEmail = user?.email ?: "Unknown account",
                        onUnauthorizedEmail = onUnauthorizedEmail,
                    )
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onUnauthorizedEmail: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    // Exactly one credential option per GetCredentialRequest (API 36 responsiveness)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = authResult.user
                val role = resolveAdminRole(context, user)
                if (user != null && role != AdminRole.NONE) {
                    onAuthSuccess()
                } else {
                    rejectUnauthorized(
                        credentialManager = credentialManager,
                        badEmail = user?.email ?: "Unknown account",
                        onUnauthorizedEmail = onUnauthorizedEmail,
                    )
                }
            } else {
                onAuthError("Unexpected credential type received from Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val msg = e.message.orEmpty()
            val isExplicitUserDismiss =
                msg.contains("cancelled by the user", ignoreCase = true) ||
                msg.contains("canceled by the user", ignoreCase = true) ||
                msg.contains("user cancel", ignoreCase = true) ||
                msg.contains("dismissed", ignoreCase = true)
            if (isExplicitUserDismiss) {
                onAuthCancelled()
            } else if (msg.isBlank()) {
                onAuthError("Sign-in did not complete. Please try again. If it keeps returning here, verify this APK's SHA-1 fingerprint is added in Firebase Console.")
            } else {
                onAuthError("Google Sign-In error: $msg\n\nIf this APK was built on GitHub Actions, add its SHA-1 fingerprint in Firebase Console → Project Settings → Android app.")
            }
        } catch (e: CancellationException) {
            // Re-throw so LeftCompositionCancellationException never logs as failure
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            val raw = e.localizedMessage ?: e.message ?: "Google Sign-In failed. Please try again."
            val hint = if (
                raw.contains("reauth", ignoreCase = true) ||
                raw.contains("developer", ignoreCase = true) ||
                raw.contains("10:", ignoreCase = true) ||
                raw.contains("28444", ignoreCase = true) ||
                raw.contains("NoCredential", ignoreCase = true) ||
                raw.contains("fingerprint", ignoreCase = true)
            ) {
                "\n\nTip: Make sure this APK's SHA-1 fingerprint is added in Firebase Console → Project Settings → Your apps → com.aistudio.rambhavan.kqnrvx."
            } else ""
            onAuthError("$raw$hint")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
