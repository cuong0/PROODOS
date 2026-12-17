package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap

/**
 * Centralized encrypted storage manager backed by AndroidX Security Crypto
 * (EncryptedSharedPreferences + AES256_GCM MasterKey in AndroidKeyStore).
 *
 * Features:
 * - Caches opened SharedPreferences instances per file name so Keystore I/O runs once
 *   and OnSharedPreferenceChangeListener works consistently across callers.
 * - Automatically migrates existing entries from legacy plaintext SharedPreferences
 *   into the encrypted store so existing users never lose their active session or settings,
 *   then clears and deletes the legacy plaintext file once migration commits.
 * - Self-heals corrupted Keystore entries by resetting and retrying once, and safely falls
 *   back to private SharedPreferences if the device Keystore is permanently unavailable,
 *   guaranteeing the app never crashes.
 */
object SecurePrefsHelper {
    private const val TAG = "SecurePrefsHelper"

    const val ACCOUNT_PREFS_LEGACY = "registered_user_accounts"
    const val APP_PREFS_LEGACY = "proodos_prefs"

    private const val ENCRYPTED_SUFFIX = "_encrypted"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private val cache = ConcurrentHashMap<String, SharedPreferences>()
    private val initLock = Any()

    /**
     * Encrypted SharedPreferences for sensitive authentication credentials,
     * account hashes/salts, and active login session state.
     */
    fun getAccountPrefs(context: Context): SharedPreferences {
        return getEncryptedPrefs(context, ACCOUNT_PREFS_LEGACY)
    }

    /**
     * Encrypted SharedPreferences for application settings, financial adjustments,
     * and store/invoice metadata.
     */
    fun getAppPrefs(context: Context): SharedPreferences {
        return getEncryptedPrefs(context, APP_PREFS_LEGACY)
    }

    /**
     * Returns an EncryptedSharedPreferences instance backed by AES256_GCM MasterKey,
     * automatically migrating any existing legacy entries from [legacyFileName].
     */
    @Suppress("DEPRECATION")
    fun getEncryptedPrefs(context: Context, legacyFileName: String): SharedPreferences {
        cache[legacyFileName]?.let { return it }

        synchronized(initLock) {
            cache[legacyFileName]?.let { return it }

            val appContext = context.applicationContext ?: context
            val encryptedFileName = "${legacyFileName}$ENCRYPTED_SUFFIX"

            val prefs = createEncryptedPrefsWithRecovery(appContext, encryptedFileName, legacyFileName)
            cache[legacyFileName] = prefs
            return prefs
        }
    }

    /**
     * Clears both encrypted and any remaining legacy plaintext SharedPreferences for accounts.
     */
    fun clearAccountPrefs(context: Context) {
        clearPrefs(context, ACCOUNT_PREFS_LEGACY)
    }

    /**
     * Clears both encrypted and any remaining legacy plaintext SharedPreferences for app settings.
     */
    fun clearAppPrefs(context: Context) {
        clearPrefs(context, APP_PREFS_LEGACY)
    }

    /**
     * Clears both the encrypted preferences store and any leftover legacy plaintext file.
     */
    fun clearPrefs(context: Context, legacyFileName: String) {
        val appContext = context.applicationContext ?: context
        try {
            getEncryptedPrefs(appContext, legacyFileName).edit().clear().commit()
        } catch (e: Exception) {
            Log.w(TAG, "Error clearing encrypted prefs '$legacyFileName': ${e.message}")
        }
        try {
            appContext.getSharedPreferences(legacyFileName, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            appContext.deleteSharedPreferences(legacyFileName)
        } catch (e: Exception) {
            Log.w(TAG, "Error clearing legacy prefs '$legacyFileName': ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun createEncryptedPrefsWithRecovery(
        appContext: Context,
        encryptedFileName: String,
        legacyFileName: String
    ): SharedPreferences {
        // Attempt 1: Normal creation with AES256_GCM MasterKey
        try {
            val encrypted = buildEncryptedSharedPreferences(appContext, encryptedFileName)
            migrateLegacyPrefsIfNeeded(appContext, legacyFileName, encrypted)
            return encrypted
        } catch (firstError: Exception) {
            Log.w(
                TAG,
                "EncryptedSharedPreferences init failed for '$encryptedFileName', attempting Keystore recovery: ${firstError.message}"
            )
        }

        // Attempt 2: Self-heal corrupted encrypted prefs file & Keystore master key, then retry once
        try {
            appContext.deleteSharedPreferences(encryptedFileName)
            deleteMasterKeyAlias()
            val encrypted = buildEncryptedSharedPreferences(appContext, encryptedFileName)
            migrateLegacyPrefsIfNeeded(appContext, legacyFileName, encrypted)
            return encrypted
        } catch (retryError: Exception) {
            Log.e(
                TAG,
                "Keystore recovery failed for '$encryptedFileName'; falling back to private SharedPreferences without crashing.",
                retryError
            )
            return appContext.getSharedPreferences(legacyFileName, Context.MODE_PRIVATE)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildEncryptedSharedPreferences(
        appContext: Context,
        encryptedFileName: String
    ): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            encryptedFileName,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Suppress("DEPRECATION")
    private fun deleteMasterKeyAlias() {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
            keyStore.load(null)
            if (keyStore.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
                keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete AndroidKeyStore master key alias: ${e.message}")
        }
    }

    /**
     * Migrates all existing entries from the legacy plaintext SharedPreferences file
     * into [targetEncryptedPrefs] without overwriting keys already present in the encrypted store.
     * Clears and removes the legacy file only after the encrypted commit succeeds.
     */
    private fun migrateLegacyPrefsIfNeeded(
        appContext: Context,
        legacyFileName: String,
        targetEncryptedPrefs: SharedPreferences
    ) {
        try {
            val legacyPrefs = appContext.getSharedPreferences(legacyFileName, Context.MODE_PRIVATE)
            val legacyEntries = legacyPrefs.all
            if (legacyEntries.isNullOrEmpty()) return

            val editor = targetEncryptedPrefs.edit()
            var copiedCount = 0

            for ((key, value) in legacyEntries) {
                if (key.isNullOrEmpty() || value == null) continue
                // Never overwrite newer data already stored in the encrypted prefs
                if (targetEncryptedPrefs.contains(key)) continue

                when (value) {
                    is String -> {
                        editor.putString(key, value)
                        copiedCount++
                    }
                    is Boolean -> {
                        editor.putBoolean(key, value)
                        copiedCount++
                    }
                    is Int -> {
                        editor.putInt(key, value)
                        copiedCount++
                    }
                    is Long -> {
                        editor.putLong(key, value)
                        copiedCount++
                    }
                    is Float -> {
                        editor.putFloat(key, value)
                        copiedCount++
                    }
                    is Set<*> -> {
                        val stringSet = value.filterIsInstance<String>().toSet()
                        editor.putStringSet(key, stringSet)
                        copiedCount++
                    }
                }
            }

            val committed = if (copiedCount > 0) editor.commit() else true
            if (committed) {
                legacyPrefs.edit().clear().commit()
                appContext.deleteSharedPreferences(legacyFileName)
                Log.i(TAG, "Migrated $copiedCount entries from '$legacyFileName' to encrypted storage.")
            } else {
                Log.w(TAG, "Encrypted migration commit failed for '$legacyFileName'; keeping legacy file intact.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Legacy prefs migration error for '$legacyFileName': ${e.message}")
        }
    }
}
