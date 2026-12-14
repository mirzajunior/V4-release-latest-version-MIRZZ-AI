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
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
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
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tidak dapat membuka Google Sign-In tanpa konteks Activity.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onAuthError(
            "Konfigurasi Google Sign-In belum aktif di APK ini. Gunakan Daftar/Masuk Email atau Mode Lokal."
        )
        return
    }
    if (clientId.isEmpty()) {
        onAuthError(
            "Web Client ID Google kosong di google-services.json. Gunakan Daftar/Masuk Email atau Mode Lokal."
        )
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipe kredensial Google tidak dikenali.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device: ${e.message}", e)
            onAuthError(
                "Belum ada akun Google yang aktif di perangkat/emulator ini. Tambahkan akun Google di Setelan HP atau gunakan Daftar Email / Mode Lokal."
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Credential provider configuration error: ${e.message}", e)
            onAuthError(
                "Layanan Google Play / Credential Manager belum tersedia di perangkat ini. Gunakan Daftar Email atau Mode Lokal."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google CredentialManager failed: ${e.type} - ${e.message}", e)
            val detail = e.message.orEmpty()
            val friendly = when {
                "10" in detail || "DEVELOPER_ERROR" in detail || "Cannot find a matching" in detail ->
                    "Sidik jari SHA-1 APK atau OAuth Google belum cocok dengan Firebase Console. Gunakan Masuk/Daftar Email atau Mode Lokal."
                "16" in detail || "reauth" in detail.lowercase() ->
                    "Sesi akun Google di perangkat perlu disegarkan. Coba lagi atau gunakan Email / Mode Lokal."
                else ->
                    "Login Google gagal (${e.localizedMessage ?: "layanan tidak merespons"}). Coba Email atau Mode Lokal."
            }
            onAuthError(friendly)
        } catch (e: FirebaseNetworkException) {
            onAuthError("Koneksi internet bermasalah saat menghubungi server Google/Firebase. Coba lagi atau pakai Mode Lokal.")
        } catch (e: FirebaseAuthException) {
            onAuthError(mapFirebaseAuthException(e, fallback = "Gagal memverifikasi akun Google ke Firebase."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Gagal masuk dengan Google.")
        }
    }
}

fun signInWithEmail(
    email: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onOperationNotAllowedFallback: (displayName: String, email: String) -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidUserException) {
            onError("Akun dengan email ini belum terdaftar. Silakan pindah ke tab Daftar.")
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            onError("Email atau kata sandi salah, atau akun belum dibuat. Periksa lagi atau pindah ke tab Daftar.")
        } catch (_: FirebaseNetworkException) {
            onError("Tidak ada koneksi internet ke server login. Periksa jaringan atau klik Lanjutkan Mode Lokal.")
        } catch (_: FirebaseTooManyRequestsException) {
            onError("Terlalu banyak percobaan login. Tunggu beberapa saat atau lanjutkan lewat Mode Lokal.")
        } catch (e: FirebaseAuthException) {
            if (isAuthProviderNotConfigured(e)) {
                val fallbackName = cleanEmail.substringBefore("@").ifBlank { "Pengguna MirzzAiCode" }
                onOperationNotAllowedFallback(fallbackName, cleanEmail)
            } else {
                onError(mapFirebaseAuthException(e, fallback = "Gagal masuk dengan email."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            if (isAuthConfigurationErrorMessage(e.message)) {
                val fallbackName = cleanEmail.substringBefore("@").ifBlank { "Pengguna MirzzAiCode" }
                onOperationNotAllowedFallback(fallbackName, cleanEmail)
            } else {
                onError(e.localizedMessage ?: "Gagal masuk dengan email.")
            }
        }
    }
}

fun registerWithEmail(
    fullName: String,
    email: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onOperationNotAllowedFallback: (displayName: String, email: String) -> Unit,
    onError: (String) -> Unit
) {
    val cleanName = fullName.trim()
    val cleanEmail = email.trim()
    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            if (cleanName.isNotEmpty()) {
                withContext(NonCancellable) {
                    try {
                        val profileUpdate = userProfileChangeRequest { displayName = cleanName }
                        result.user?.updateProfile(profileUpdate)?.await()
                        result.user?.reload()?.await()
                    } catch (profileErr: Exception) {
                        Log.w(TAG, "Profile displayName update skipped: ${profileErr.message}")
                    }
                }
            }
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthWeakPasswordException) {
            onError("Kata sandi terlalu lemah. Gunakan minimal 6 karakter.")
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            onError("Format alamat email tidak valid.")
        } catch (_: FirebaseAuthUserCollisionException) {
            onError("Email ini sudah terdaftar. Silakan masuk di tab Masuk.")
        } catch (_: FirebaseNetworkException) {
            onError("Tidak ada koneksi internet saat mendaftar. Periksa jaringan atau gunakan Mode Lokal.")
        } catch (_: FirebaseTooManyRequestsException) {
            onError("Terlalu banyak permintaan pendaftaran. Tunggu sejenak atau pakai Mode Lokal.")
        } catch (e: FirebaseAuthException) {
            if (isAuthProviderNotConfigured(e)) {
                val fallbackName = cleanName.ifBlank { cleanEmail.substringBefore("@") }
                onOperationNotAllowedFallback(fallbackName, cleanEmail)
            } else {
                onError(mapFirebaseAuthException(e, fallback = "Gagal membuat akun baru."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed", e)
            if (isAuthConfigurationErrorMessage(e.message)) {
                val fallbackName = cleanName.ifBlank { cleanEmail.substringBefore("@") }
                onOperationNotAllowedFallback(fallbackName, cleanEmail)
            } else {
                onError(e.localizedMessage ?: "Gagal mendaftarkan akun.")
            }
        }
    }
}

fun sendPasswordReset(
    email: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidUserException) {
            onError("Email ini belum terdaftar di Firebase.")
        } catch (_: FirebaseNetworkException) {
            onError("Koneksi internet bermasalah. Tidak bisa mengirim email reset sandi.")
        } catch (e: FirebaseAuthException) {
            onError(mapFirebaseAuthException(e, fallback = "Gagal mengirim email reset kata sandi."))
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Gagal mengirim email reset kata sandi.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private fun isAuthProviderNotConfigured(e: FirebaseAuthException): Boolean {
    return e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
        isAuthConfigurationErrorMessage(e.message)
}

private fun isAuthConfigurationErrorMessage(message: String?): Boolean {
    val upper = message.orEmpty().uppercase()
    return "CONFIGURATION_NOT_FOUND" in upper || "OPERATION_NOT_ALLOWED" in upper
}

private fun mapFirebaseAuthException(e: FirebaseAuthException, fallback: String): String {
    return when (e.errorCode) {
        "ERROR_USER_DISABLED" -> "Akun ini sedang dinonaktifkan oleh administrator."
        "ERROR_INVALID_EMAIL" -> "Format alamat email tidak valid."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Koneksi jaringan ke Firebase gagal. Periksa internet atau gunakan Mode Lokal."
        "ERROR_TOO_MANY_REQUESTS" -> "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Metode login ini belum diaktifkan di Firebase Console. Silakan pakai Mode Lokal."
        else -> e.localizedMessage ?: fallback
    }
}
