package com.openwind.app.core.auth.config

/**
 * Zitadel OIDC and OpenWind Backend Configuration.
 *
 * Configurable properties for OAuth 2.0 / OpenID Connect authorization code flow with PKCE
 * and OpenWind post-login access verification.
 *
 * Default endpoints are tailored for standard Android emulator development against local services:
 * - 10.0.2.2:8080 -> Zitadel Identity Provider
 * - 10.0.2.2:3000 -> OpenWind Hono Backend Server
 *
 * For physical devices or staging/production environments, update [issuerUrl], [openWindApiBaseUrl],
 * and [clientId] to your reachable hosts and registered Zitadel Native application ID.
 */
data class AuthConfig(
    val issuerUrl: String = DEFAULT_ISSUER_URL,
    val clientId: String = DEFAULT_CLIENT_ID,
    val redirectUri: String = DEFAULT_REDIRECT_URI,
    val openWindApiBaseUrl: String = DEFAULT_OPENWIND_API_BASE_URL,
    val scopes: List<String> = DEFAULT_SCOPES,
    val audience: String? = DEFAULT_AUDIENCE,
    val useDiscovery: Boolean = false
) {
    companion object {
        private const val PREFS_NAME = "openwind_auth_config"
        private const val KEY_ISSUER = "key_issuer_url"
        private const val KEY_CLIENT_ID = "key_client_id"
        private const val KEY_REDIRECT_URI = "key_redirect_uri"
        private const val KEY_API_URL = "key_api_url"

        // Production OpenWind & Zitadel (Live Environment)
        const val DEFAULT_ISSUER_URL = "https://owzitadel.rokkalabs.com"
        const val DEFAULT_CLIENT_ID = "378676040299446274"
        const val DEFAULT_REDIRECT_URI = "https://openwind.rokkalabs.com/auth/callback"
        const val DEFAULT_OPENWIND_API_BASE_URL = "https://openwind.rokkalabs.com"
        const val DEFAULT_AUDIENCE = "platform-api"

        // Local development endpoints
        const val LOCAL_ISSUER_URL = "http://localhost:8080"
        const val LOCAL_OPENWIND_API_BASE_URL = "http://localhost:3000"
        const val EMULATOR_ISSUER_URL = "http://10.0.2.2:8080"
        const val EMULATOR_OPENWIND_API_BASE_URL = "http://10.0.2.2:3000"
        const val NATIVE_REDIRECT_URI = "com.business.jmv.openwind:/oauth2redirect"

        /**
         * Required Zitadel OIDC scopes:
         * - openid, profile, email: basic user identity claims
         * - urn:zitadel:iam:org:project:roles: supplies assigned roles checked by OpenWind getAccessHandler
         * - urn:zitadel:iam:user:resourceowner: supplies the organization / tenant ID claim
         * - offline_access: requests a refresh token for silent background renewal
         */
        val DEFAULT_SCOPES = listOf(
            "openid",
            "profile",
            "email",
            "urn:zitadel:iam:org:project:roles",
            "urn:zitadel:iam:user:resourceowner",
            "offline_access"
        )

        @Volatile
        private var activeConfig: AuthConfig = AuthConfig()

        fun current(): AuthConfig = activeConfig

        fun update(config: AuthConfig) {
            activeConfig = config
        }

        fun initFromContext(context: android.content.Context): AuthConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            val storedIssuer = prefs.getString(KEY_ISSUER, null)
            val isLocalStored = storedIssuer?.contains("10.0.2.2") == true || storedIssuer?.contains("localhost") == true

            val issuer = if (storedIssuer.isNullOrBlank() || isLocalStored) DEFAULT_ISSUER_URL else storedIssuer
            val clientId = if (isLocalStored) DEFAULT_CLIENT_ID else (prefs.getString(KEY_CLIENT_ID, DEFAULT_CLIENT_ID) ?: DEFAULT_CLIENT_ID)
            val redirectUri = if (isLocalStored) DEFAULT_REDIRECT_URI else (prefs.getString(KEY_REDIRECT_URI, DEFAULT_REDIRECT_URI) ?: DEFAULT_REDIRECT_URI)
            val apiUrl = if (isLocalStored) DEFAULT_OPENWIND_API_BASE_URL else (prefs.getString(KEY_API_URL, DEFAULT_OPENWIND_API_BASE_URL) ?: DEFAULT_OPENWIND_API_BASE_URL)

            val config = AuthConfig(
                issuerUrl = issuer,
                clientId = clientId,
                redirectUri = redirectUri,
                openWindApiBaseUrl = apiUrl,
                scopes = DEFAULT_SCOPES,
                audience = DEFAULT_AUDIENCE,
                useDiscovery = false
            )
            activeConfig = config
            return config
        }

        fun save(context: android.content.Context, config: AuthConfig) {
            activeConfig = config
            context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ISSUER, config.issuerUrl)
                .putString(KEY_CLIENT_ID, config.clientId)
                .putString(KEY_REDIRECT_URI, config.redirectUri)
                .putString(KEY_API_URL, config.openWindApiBaseUrl)
                .apply()
        }
    }
}
