package com.openwind.app.core.auth.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Secure token storage backed by Android Keystore and EncryptedSharedPreferences (AES256-GCM).
 *
 * Persists serialized AppAuth AuthState, verified tenantId, and assigned roles.
 * Sensitive token materials (access, refresh, ID tokens) are never logged or stored in cleartext.
 */
class EncryptedTokenStorage(context: Context) : TokenStorage {

    private val prefs: SharedPreferences by lazy {
        try {
            createEncryptedPrefs(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize EncryptedSharedPreferences, resetting corrupted key", e)
            context.deleteSharedPreferences(PREFS_NAME)
            createEncryptedPrefs(context)
        }
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override fun saveAuthStateJson(authStateJson: String) {
        prefs.edit().putString(KEY_AUTH_STATE, authStateJson).apply()
    }

    override fun getAuthStateJson(): String? {
        return prefs.getString(KEY_AUTH_STATE, null)
    }

    override fun saveUserSession(tenantId: String, roles: List<String>) {
        prefs.edit()
            .putString(KEY_TENANT_ID, tenantId)
            .putString(KEY_ROLES, roles.joinToString(","))
            .apply()
    }

    override fun getTenantId(): String? {
        return prefs.getString(KEY_TENANT_ID, null)
    }

    override fun getRoles(): List<String> {
        val raw = prefs.getString(KEY_ROLES, null) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    override fun hasValidSession(): Boolean {
        return !getAuthStateJson().isNullOrBlank() && !getTenantId().isNullOrBlank()
    }

    companion object {
        private const val TAG = "EncryptedTokenStorage"
        private const val PREFS_NAME = "openwind_secure_auth_prefs"
        private const val KEY_AUTH_STATE = "key_auth_state_json"
        private const val KEY_TENANT_ID = "key_tenant_id"
        private const val KEY_ROLES = "key_user_roles"
    }
}
