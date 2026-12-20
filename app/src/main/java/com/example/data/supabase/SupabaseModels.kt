package com.example.data.supabase

import android.net.Uri

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String,
    val fullName: String = "",
) {
    fun isExpired(nowEpochSec: Long = System.currentTimeMillis() / 1000L, bufferSec: Long = 60L): Boolean =
        expiresAtEpochSec <= (nowEpochSec + bufferSec)
}

sealed interface AuthResult {
    data class Authenticated(val session: SupabaseSession) : AuthResult
    data class EmailConfirmationRequired(val email: String) : AuthResult
}

sealed interface AuthDeepLink {
    data class Recovery(val accessToken: String, val refreshToken: String) : AuthDeepLink
    data class Verification(val accessToken: String, val refreshToken: String) : AuthDeepLink
    data class Error(val message: String) : AuthDeepLink
}

class SupabaseException(
    val userMessage: String,
    val statusCode: Int = 0,
    val errorCode: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

object AuthValidators {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(clean) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validatePassword(password: String, isSignUp: Boolean): String? = when {
        password.isEmpty() -> "Password is required."
        isSignUp && password.length < 8 -> "Password must be at least 8 characters."
        isSignUp && !password.any { it.isDigit() } -> "Include at least one number in your password."
        isSignUp && !password.any { it.isLetter() } -> "Include at least one letter in your password."
        else -> null
    }

    fun validateFullName(name: String): String? =
        if (name.trim().length < 2) "Please enter your full name." else null

    /**
     * Parses Supabase Auth redirect callbacks (fragment #access_token=... or query ?error=...).
     * Never logs tokens or sensitive query parameters.
     */
    fun parseDeepLink(uri: Uri?): AuthDeepLink? {
        if (uri == null) return null
        if (uri.scheme != SupabaseConfig.AUTH_CALLBACK_SCHEME) return null
        if (uri.host != SupabaseConfig.AUTH_CALLBACK_HOST) return null
        if (uri.path?.startsWith(SupabaseConfig.AUTH_CALLBACK_PATH) != true) return null

        val params = mutableMapOf<String, String>()
        uri.fragment?.split('&')?.forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = Uri.decode(pair.substring(0, idx))
                val v = Uri.decode(pair.substring(idx + 1))
                params[k] = v
            }
        }
        uri.queryParameterNames.forEach { name ->
            uri.getQueryParameter(name)?.let { params.putIfAbsent(name, it) }
        }

        val err = params["error_description"] ?: params["error"]
        if (!err.isNullOrBlank()) {
            return AuthDeepLink.Error(err.replace('+', ' '))
        }

        val type = params["type"].orEmpty().lowercase()
        val accessToken = params["access_token"].orEmpty()
        val refreshToken = params["refresh_token"].orEmpty()
        if (accessToken.isBlank()) {
            return AuthDeepLink.Error("Authentication link is invalid or has expired.")
        }

        return when (type) {
            "recovery" -> AuthDeepLink.Recovery(accessToken = accessToken, refreshToken = refreshToken)
            else -> AuthDeepLink.Verification(accessToken = accessToken, refreshToken = refreshToken)
        }
    }
}
