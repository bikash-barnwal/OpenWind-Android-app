package com.openwind.app.core.auth.storage

/**
 * Interface defining secure persistence of AppAuth state and verified user session.
 */
interface TokenStorage {
    fun saveAuthStateJson(authStateJson: String)
    fun getAuthStateJson(): String?
    fun saveUserSession(tenantId: String, roles: List<String>)
    fun getTenantId(): String?
    fun getRoles(): List<String>
    fun clear()
    fun hasValidSession(): Boolean
}

/**
 * In-memory implementation useful for automated unit tests without Android KeyStore dependencies.
 */
class InMemoryTokenStorage : TokenStorage {
    private var authStateJson: String? = null
    private var tenantId: String? = null
    private var roles: List<String> = emptyList()

    override fun saveAuthStateJson(authStateJson: String) {
        this.authStateJson = authStateJson
    }

    override fun getAuthStateJson(): String? = authStateJson

    override fun saveUserSession(tenantId: String, roles: List<String>) {
        this.tenantId = tenantId
        this.roles = roles
    }

    override fun getTenantId(): String? = tenantId

    override fun getRoles(): List<String> = roles

    override fun clear() {
        authStateJson = null
        tenantId = null
        roles = emptyList()
    }

    override fun hasValidSession(): Boolean {
        return !authStateJson.isNullOrBlank() && !tenantId.isNullOrBlank()
    }
}
