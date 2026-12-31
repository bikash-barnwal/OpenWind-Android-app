package com.openwind.app.core.auth.model

/**
 * Clean data models representing authentication tokens, session data, and backend access verification results.
 */

data class AuthTokens(
    val accessToken: String,
    val idToken: String?,
    val refreshToken: String?,
    val accessTokenExpirationTime: Long?
)

data class UserSession(
    val userId: String?,
    val tenantId: String,
    val roles: List<String>,
    val email: String?,
    val displayName: String?
)

enum class AccessErrorCode {
    NO_ROLE,
    TENANT_SUSPENDED,
    TENANT_TRIAL_EXPIRED,
    TENANT_NOT_FOUND,
    RATE_LIMITED,
    UNAUTHORIZED,
    ACCESS_NOT_ALLOWED,
    UNKNOWN
}

sealed class AccessVerificationResult {
    data class Success(
        val tenantId: String,
        val roles: List<String>
    ) : AccessVerificationResult()

    data class Denied(
        val code: AccessErrorCode,
        val message: String
    ) : AccessVerificationResult()

    data class NetworkError(
        val message: String,
        val cause: Throwable? = null
    ) : AccessVerificationResult()

    data class ServerError(
        val statusCode: Int,
        val message: String
    ) : AccessVerificationResult()
}

sealed class LoginResult {
    data class Success(
        val tenantId: String,
        val roles: List<String>
    ) : LoginResult()

    data object Cancelled : LoginResult()

    data class Error(
        val code: String?,
        val message: String,
        val cause: Throwable? = null
    ) : LoginResult()
}
