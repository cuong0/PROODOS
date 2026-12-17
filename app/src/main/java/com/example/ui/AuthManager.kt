package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CreateRestoreCredentialRequest
import androidx.credentials.CreateRestoreCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetRestoreCredentialOption
import androidx.credentials.RestoreCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.CreateCredentialProviderConfigurationException
import androidx.credentials.exceptions.CreateCredentialUnsupportedException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.restorecredential.CreateRestoreCredentialDomException
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class RestoreCredentialCreationResult(
    val credentialId: String,
    val responseJson: String,
    val publicKeySpki: String?,
    val isCloudBackedUp: Boolean
)

data class RestoreCredentialAssertion(
    val credentialId: String,
    val userId: String,
    val authenticationResponseJson: String,
    val authenticatorDataBase64Url: String,
    val clientDataJsonBase64Url: String,
    val signatureBase64Url: String
)

object AuthManager {
    private const val TAG = "AuthManager"
    private const val RP_ID = "round-reality-349013.firebaseapp.com"
    private const val RP_NAME = "Proodos"
    private const val RESTORE_MARKER_FILE = "has_synced_restore_credential.json"

    private val secureRandom = SecureRandom()

    // SHA-1 hashes registered in google-services.json
    private val REGISTERED_CERT_HASHES = setOf(
        "a8f4b16868c4b1eb6ab20a0fff2a2c5cb20135ec",
        "cdebb6d8b2599a770ae8091efef6b9a0a988ddfb"
    )

    tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    /**
     * Checks whether the currently running APK is signed with a certificate whose SHA-1
     * is registered in google-services.json. On Google Play Console (Internal / Closed / Production),
     * Play App Signing re-signs the APK with a different certificate, causing CredentialManager
     * OAuth token requests to return RESULT_CANCELED unless the Play SHA-1 is manually added in Firebase.
     */
    fun isGoogleSignInCertRegistered(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val pkgName = context.packageName
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners ?: info.signingInfo?.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures
            }
            if (signatures.isNullOrEmpty()) return false
            val md = MessageDigest.getInstance("SHA-1")
            signatures.any { sig ->
                val sha1Hex = md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
                REGISTERED_CERT_HASHES.contains(sha1Hex.lowercase())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not verify APK signing certificate SHA-1: ${e.message}")
            false
        }
    }

    // =========================================================================
    // Android Credential Manager — Restore Credentials
    // =========================================================================

    private fun base64UrlEncode(bytes: ByteArray): String {
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun base64UrlDecode(encoded: String): ByteArray {
        return Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateChallenge(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return base64UrlEncode(bytes)
    }

    private fun encodeUserIdForWebAuthn(userId: String): String {
        val rawBytes = userId.toByteArray(Charsets.UTF_8)
        // WebAuthn requires user.id to decode to 1..64 bytes
        val boundedBytes = if (rawBytes.size <= 64) {
            rawBytes
        } else {
            MessageDigest.getInstance("SHA-256").digest(rawBytes)
        }
        return base64UrlEncode(boundedBytes)
    }

    private fun buildCreateRestoreCredentialJson(
        userId: String,
        userName: String,
        displayName: String,
        challenge: String
    ): String {
        val safeUserName = userName.ifBlank { userId }
        val safeDisplayName = displayName.ifBlank { safeUserName }
        return JSONObject().apply {
            put("challenge", challenge)
            put("rp", JSONObject().apply {
                put("name", RP_NAME)
                put("id", RP_ID)
            })
            put("user", JSONObject().apply {
                put("id", encodeUserIdForWebAuthn(userId))
                put("name", safeUserName)
                put("displayName", safeDisplayName)
            })
            put("pubKeyCredParams", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "public-key")
                    put("alg", -7) // ES256 (ECDSA P-256)
                })
                put(JSONObject().apply {
                    put("type", "public-key")
                    put("alg", -257) // RS256 compatibility
                })
            })
            put("attestation", "none")
            put("excludeCredentials", JSONArray())
            put("authenticatorSelection", JSONObject().apply {
                put("requireResidentKey", true)
                put("residentKey", "required")
                put("userVerification", "discouraged")
            })
        }.toString()
    }

    private fun buildGetRestoreCredentialJson(challenge: String): String {
        return JSONObject().apply {
            put("challenge", challenge)
            put("allowCredentials", JSONArray())
            put("rpId", RP_ID)
            put("userVerification", "discouraged")
        }.toString()
    }

    private fun getRestoreMarkerFile(context: Context): File {
        // Store exclusively in noBackupFilesDir so Auto Backup never copies the sync marker to a new device
        return File(context.noBackupFilesDir, RESTORE_MARKER_FILE)
    }

    fun hasSyncedRestoreCredential(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return try {
            val file = getRestoreMarkerFile(context)
            if (!file.exists()) return false
            val json = JSONObject(file.readText(Charsets.UTF_8))
            json.optString("userId", "") == userId && json.optString("credentialId", "").isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun getSyncedRestoreCredentialId(context: Context): String? {
        return try {
            val file = getRestoreMarkerFile(context)
            if (!file.exists()) return null
            val json = JSONObject(file.readText(Charsets.UTF_8))
            json.optString("credentialId", "").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun saveRestoreCredentialMarker(context: Context, userId: String, credentialId: String) {
        try {
            val file = getRestoreMarkerFile(context)
            val payload = JSONObject().apply {
                put("userId", userId)
                put("credentialId", credentialId)
                put("syncedAt", System.currentTimeMillis())
            }
            file.writeText(payload.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to write restore credential sync marker: ${e.message}")
        }
    }

    fun clearRestoreCredentialMarker(context: Context) {
        try {
            val file = getRestoreMarkerFile(context)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to delete restore credential sync marker: ${e.message}")
        }
    }

    /**
     * Creates a Restore Credential after successful authentication so the user can be restored
     * silently when migrating to a new device. Tries E2EE cloud backup first and falls back to
     * local D2D transfer if cloud E2EE is unavailable. Fails silently on unsupported devices.
     */
    suspend fun createRestoreCredential(
        context: Context,
        userId: String,
        userName: String,
        displayName: String,
        credentialManager: CredentialManager = CredentialManager.create(context)
    ): RestoreCredentialCreationResult? = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext null

        val challenge = generateChallenge()
        val requestJson = buildCreateRestoreCredentialJson(
            userId = userId,
            userName = userName,
            displayName = displayName,
            challenge = challenge
        )

        var cloudBackupEnabled = true
        val createResponse = try {
            withTimeoutOrNull(6000L) {
                credentialManager.createCredential(
                    context = context,
                    request = CreateRestoreCredentialRequest(
                        requestJson = requestJson,
                        isCloudBackupEnabled = true
                    )
                )
            }
        } catch (e: E2eeUnavailableException) {
            Log.i(TAG, "Cloud E2EE unavailable for Restore Credential; falling back to local D2D restore")
            cloudBackupEnabled = false
            try {
                withTimeoutOrNull(6000L) {
                    credentialManager.createCredential(
                        context = context,
                        request = CreateRestoreCredentialRequest(
                            requestJson = requestJson,
                            isCloudBackupEnabled = false
                        )
                    )
                }
            } catch (fallbackEx: Exception) {
                Log.w(TAG, "D2D fallback Restore Credential creation skipped: ${fallbackEx.message}")
                null
            }
        } catch (e: CreateRestoreCredentialDomException) {
            Log.w(TAG, "Restore Credential DOM error: ${e.message}")
            null
        } catch (e: CreateCredentialUnsupportedException) {
            Log.i(TAG, "Restore Credentials not supported on this device")
            null
        } catch (e: CreateCredentialProviderConfigurationException) {
            Log.i(TAG, "Restore Credentials provider unavailable on this device")
            null
        } catch (e: CreateCredentialException) {
            Log.w(TAG, "Create Restore Credential failed safely: ${e.type} - ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Restore Credential creation skipped safely: ${e.message}")
            null
        }

        val restoreResponse = createResponse as? CreateRestoreCredentialResponse ?: return@withContext null
        return@withContext try {
            val responseObj = JSONObject(restoreResponse.responseJson)
            val credentialId = responseObj.optString("id", "").ifBlank {
                responseObj.optString("rawId", "")
            }
            if (credentialId.isBlank()) {
                Log.w(TAG, "Restore Credential response missing credential ID")
                return@withContext null
            }
            val innerResponse = responseObj.optJSONObject("response")
            val publicKeySpki = innerResponse?.optString("publicKey", "")?.takeIf { it.isNotBlank() }

            saveRestoreCredentialMarker(context, userId, credentialId)
            Log.i(TAG, "Restore Credential created successfully (cloudBackup=$cloudBackupEnabled)")
            RestoreCredentialCreationResult(
                credentialId = credentialId,
                responseJson = restoreResponse.responseJson,
                publicKeySpki = publicKeySpki,
                isCloudBackedUp = cloudBackupEnabled
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse Restore Credential creation response: ${e.message}")
            null
        }
    }

    /**
     * Attempts to silently retrieve a Restore Credential on first launch on a new device.
     * Validates the WebAuthn challenge and userHandle, and returns null silently if no restore
     * key exists or the device does not support Restore Credentials.
     */
    suspend fun getRestoreCredential(
        context: Context,
        credentialManager: CredentialManager = CredentialManager.create(context)
    ): RestoreCredentialAssertion? = withContext(Dispatchers.IO) {
        val expectedChallenge = generateChallenge()
        val authenticationJson = buildGetRestoreCredentialJson(expectedChallenge)

        val getRequest = try {
            // GetRestoreCredentialOption MUST NOT be combined with any other CredentialOption
            GetCredentialRequest(listOf(GetRestoreCredentialOption(authenticationJson)))
        } catch (e: Exception) {
            Log.w(TAG, "Could not construct GetRestoreCredentialOption request: ${e.message}")
            return@withContext null
        }

        val response = try {
            withTimeoutOrNull(5000L) {
                credentialManager.getCredential(context, getRequest)
            }
        } catch (_: NoCredentialException) {
            Log.d(TAG, "No Restore Credential found on this device")
            null
        } catch (_: GetCredentialUnsupportedException) {
            Log.i(TAG, "Restore Credentials unsupported on this device")
            null
        } catch (_: GetCredentialProviderConfigurationException) {
            Log.i(TAG, "Restore Credentials provider unavailable on this device")
            null
        } catch (e: GetCredentialException) {
            Log.i(TAG, "Silent Restore Credential check skipped: ${e.type}")
            null
        } catch (e: Exception) {
            Log.i(TAG, "Silent Restore Credential check skipped safely: ${e.message}")
            null
        } ?: return@withContext null

        val credential = response.credential
        if (credential !is RestoreCredential) {
            return@withContext null
        }

        return@withContext try {
            val authJson = JSONObject(credential.authenticationResponseJson)
            val credentialId = authJson.optString("id", "").ifBlank {
                authJson.optString("rawId", "")
            }
            val assertionResp = authJson.optJSONObject("response") ?: return@withContext null
            val clientDataB64 = assertionResp.optString("clientDataJSON", "")
            val authenticatorDataB64 = assertionResp.optString("authenticatorData", "")
            val signatureB64 = assertionResp.optString("signature", "")
            val userHandleB64 = assertionResp.optString("userHandle", "")

            if (credentialId.isBlank() || clientDataB64.isBlank() || authenticatorDataB64.isBlank() || signatureB64.isBlank() || userHandleB64.isBlank()) {
                Log.w(TAG, "Incomplete Restore Credential assertion payload")
                return@withContext null
            }

            // Verify clientDataJSON type & freshly generated challenge
            val clientDataText = String(base64UrlDecode(clientDataB64), Charsets.UTF_8)
            val clientDataObj = JSONObject(clientDataText)
            val clientType = clientDataObj.optString("type", "")
            val returnedChallenge = clientDataObj.optString("challenge", "")
            if (clientType != "webauthn.get" || returnedChallenge != expectedChallenge) {
                Log.w(TAG, "Restore Credential challenge/type verification failed")
                return@withContext null
            }

            // Verify authenticatorData minimum length (37 bytes) and User Presence (UP) bit
            val authDataBytes = base64UrlDecode(authenticatorDataB64)
            if (authDataBytes.size < 37 || (authDataBytes[32].toInt() and 0x01) == 0) {
                Log.w(TAG, "Restore Credential authenticatorData flags invalid")
                return@withContext null
            }

            val userHandleBytes = base64UrlDecode(userHandleB64)
            if (userHandleBytes.isEmpty() || userHandleBytes.size > 64) {
                Log.w(TAG, "Restore Credential userHandle out of valid bounds")
                return@withContext null
            }
            val decodedUserId = String(userHandleBytes, Charsets.UTF_8).trim()
            if (decodedUserId.isBlank()) {
                return@withContext null
            }

            RestoreCredentialAssertion(
                credentialId = credentialId,
                userId = decodedUserId,
                authenticationResponseJson = credential.authenticationResponseJson,
                authenticatorDataBase64Url = authenticatorDataB64,
                clientDataJsonBase64Url = clientDataB64,
                signatureBase64Url = signatureB64
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to validate Restore Credential assertion: ${e.message}")
            null
        }
    }

    /**
     * Verifies the WebAuthn ECDSA P-256 signature over (authenticatorData || SHA-256(clientDataJSON))
     * against a stored X.509 SPKI public key.
     */
    fun verifyRestoreSignature(
        publicKeySpkiBase64Url: String,
        authenticatorDataBase64Url: String,
        clientDataJsonBase64Url: String,
        signatureBase64Url: String
    ): Boolean {
        return try {
            val spkiBytes = base64UrlDecode(publicKeySpkiBase64Url)
            val authDataBytes = base64UrlDecode(authenticatorDataBase64Url)
            val clientDataBytes = base64UrlDecode(clientDataJsonBase64Url)
            val signatureBytes = base64UrlDecode(signatureBase64Url)

            val clientDataHash = MessageDigest.getInstance("SHA-256").digest(clientDataBytes)
            val signedPayload = ByteArray(authDataBytes.size + clientDataHash.size)
            System.arraycopy(authDataBytes, 0, signedPayload, 0, authDataBytes.size)
            System.arraycopy(clientDataHash, 0, signedPayload, authDataBytes.size, clientDataHash.size)

            val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(spkiBytes))
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(signedPayload)
            verifier.verify(signatureBytes)
        } catch (e: Exception) {
            Log.w(TAG, "Restore Credential ECDSA signature verification failed: ${e.message}")
            false
        }
    }

    /**
     * Performs a dual Credential Manager clear on sign-out or account deletion:
     * 1. Clears active credential provider session state.
     * 2. Deletes the stored Restore Credential (TYPE_CLEAR_RESTORE_CREDENTIAL).
     * 3. Removes the local noBackupFilesDir sync marker.
     */
    suspend fun clearRestoreCredential(
        context: Context,
        credentialManager: CredentialManager = CredentialManager.create(context)
    ) = withContext(Dispatchers.IO) {
        try {
            withTimeoutOrNull(3000L) {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Clear active credential state skipped: ${e.message}")
        }
        try {
            withTimeoutOrNull(3000L) {
                credentialManager.clearCredentialState(
                    ClearCredentialStateRequest(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL)
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Clear Restore Credential skipped: ${e.message}")
        }
        clearRestoreCredentialMarker(context)
    }

    // =========================================================================
    // Google Sign-In & Firebase Auth
    // =========================================================================

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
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
                val result = credentialManager.getCredential(context, request)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                    withTimeoutOrNull(8000L) {
                        Firebase.auth.signInWithCredential(authCredential).await()
                    }
                    Firebase.auth.currentUser?.let { fbUser ->
                        if (!hasSyncedRestoreCredential(context, fbUser.uid)) {
                            createRestoreCredential(
                                context = context,
                                userId = fbUser.uid,
                                userName = fbUser.email.orEmpty(),
                                displayName = fbUser.displayName.orEmpty(),
                                credentialManager = credentialManager
                            )
                        }
                    }
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: Exception) {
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
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            onAuthError("Không tìm thấy cấu hình Google Client ID (default_web_client_id)")
            return
        }

        val activity = context.findActivity()
        if (activity == null) {
            onAuthError("Không tìm thấy Activity môi trường đăng nhập")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(activity, request)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                    withTimeoutOrNull(8000L) {
                        Firebase.auth.signInWithCredential(authCredential).await()
                    }
                    onAuthSuccess()
                } else {
                    onAuthError("Loại thông tin đăng nhập không hợp lệ")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                val msg = e.localizedMessage ?: "Đăng nhập Google thất bại"
                onAuthError(msg)
            }
        }
    }

    fun signOut(
        context: Context,
        credentialManager: CredentialManager,
        onSignOutComplete: () -> Unit,
        scope: CoroutineScope
    ) {
        Firebase.auth.signOut()
        scope.launch {
            try {
                clearRestoreCredential(context, credentialManager)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear credential state", e)
            } finally {
                onSignOutComplete()
            }
        }
    }
}
