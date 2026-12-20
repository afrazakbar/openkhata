package com.example.data.supabase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface AuthState {
    data object CheckingSession : AuthState
    data object Unauthenticated : AuthState
    data class AwaitingEmailConfirmation(val email: String) : AuthState
    data class PasswordRecovery(val recoveryAccessToken: String) : AuthState
    data class Authenticated(val session: SupabaseSession) : AuthState
}

/**
 * Single centralized authentication & session manager for OpenKhata.
 * Handles launch restoration, secure token refresh, sign-in, sign-up,
 * password recovery deep links, and sign-out without competing listeners.
 */
class AuthSessionManager(
    private val client: SupabaseClient,
    private val store: SecureSessionStore,
) {
    private val refreshMutex = Mutex()

    private val _authState = MutableStateFlow<AuthState>(AuthState.CheckingSession)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val currentSession: SupabaseSession?
        get() = (_authState.value as? AuthState.Authenticated)?.session

    suspend fun restoreSessionOnLaunch() {
        val saved = store.loadSession()
        if (saved == null) {
            _authState.value = AuthState.Unauthenticated
            return
        }
        if (!SupabaseConfig.isConfigured) {
            store.clearSession()
            _authState.value = AuthState.Unauthenticated
            return
        }
        try {
            val validSession = if (saved.isExpired() && saved.refreshToken.isNotBlank()) {
                client.refreshSession(saved.refreshToken)
            } else {
                // Validate the token against Supabase Auth on launch
                val verified = client.getUser(saved.accessToken)
                saved.copy(
                    userId = verified.userId,
                    email = verified.email.ifBlank { saved.email },
                    fullName = verified.fullName.ifBlank { saved.fullName },
                )
            }
            store.saveSession(validSession)
            _authState.value = AuthState.Authenticated(validSession)
        } catch (e: SupabaseException) {
            if (e.isUnauthorized || e.statusCode in 400..403) {
                store.clearSession()
                _authState.value = AuthState.Unauthenticated
            } else {
                // Network error: keep user on Sign In rather than flashing stale dashboard as authenticated
                _authState.value = AuthState.Unauthenticated
            }
        }
    }

    /** Returns a guaranteed fresh access token, refreshing automatically when needed. */
    suspend fun requireAccessToken(): String = refreshMutex.withLock {
        val active = currentSession
            ?: throw SupabaseException("Please sign in to continue.", statusCode = 401, isUnauthorized = true)
        if (!active.isExpired()) return@withLock active.accessToken
        if (active.refreshToken.isBlank()) {
            signOutLocal()
            throw SupabaseException("Session expired. Please sign in again.", statusCode = 401, isUnauthorized = true)
        }
        try {
            val refreshed = client.refreshSession(active.refreshToken)
            store.saveSession(refreshed)
            _authState.value = AuthState.Authenticated(refreshed)
            refreshed.accessToken
        } catch (e: SupabaseException) {
            if (e.isUnauthorized || e.statusCode in 400..403) {
                signOutLocal()
            }
            throw e
        }
    }

    suspend fun signIn(email: String, password: String): SupabaseSession {
        val session = client.signInWithPassword(email, password)
        store.saveSession(session)
        _authState.value = AuthState.Authenticated(session)
        return session
    }

    suspend fun signUp(fullName: String, email: String, password: String): AuthResult {
        val result = client.signUp(fullName, email, password)
        when (result) {
            is AuthResult.Authenticated -> {
                store.saveSession(result.session)
                _authState.value = AuthState.Authenticated(result.session)
            }
            is AuthResult.EmailConfirmationRequired -> {
                _authState.value = AuthState.AwaitingEmailConfirmation(result.email)
            }
        }
        return result
    }

    suspend fun resendVerification(email: String) {
        client.resendConfirmation(email)
    }

    suspend fun sendPasswordReset(email: String) {
        client.sendPasswordRecovery(email)
    }

    suspend fun completePasswordReset(recoveryAccessToken: String, newPassword: String) {
        client.updatePassword(recoveryAccessToken, newPassword)
        // Return to Sign In cleanly so the user authenticates with their new password
        store.clearSession()
        _authState.value = AuthState.Unauthenticated
    }

    suspend fun handleDeepLink(link: AuthDeepLink): String? = when (link) {
        is AuthDeepLink.Recovery -> {
            _authState.value = AuthState.PasswordRecovery(link.accessToken)
            null
        }
        is AuthDeepLink.Verification -> {
            try {
                val user = client.getUser(link.accessToken)
                val fullSession = user.copy(refreshToken = link.refreshToken)
                store.saveSession(fullSession)
                _authState.value = AuthState.Authenticated(fullSession)
                "Email verified! Welcome to OpenKhata."
            } catch (e: SupabaseException) {
                _authState.value = AuthState.Unauthenticated
                e.userMessage
            }
        }
        is AuthDeepLink.Error -> link.message
    }

    fun moveToUnauthenticated() {
        _authState.value = AuthState.Unauthenticated
    }

    suspend fun signOut() {
        val token = currentSession?.accessToken
        if (!token.isNullOrBlank()) {
            client.signOut(token)
        }
        signOutLocal()
    }

    fun signOutLocal() {
        store.clearSession()
        _authState.value = AuthState.Unauthenticated
    }
}
