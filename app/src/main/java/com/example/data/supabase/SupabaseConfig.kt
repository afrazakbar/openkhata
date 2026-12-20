package com.example.data.supabase

import com.example.BuildConfig

/**
 * Reads Supabase configuration injected at build time from AI Studio Secrets (.env / .env.example)
 * via the Secrets Gradle Plugin. Never hardcodes credentials in source code.
 */
object SupabaseConfig {
    const val AUTH_REDIRECT_URI = "openkhata://auth/callback"
    const val AUTH_CALLBACK_SCHEME = "openkhata"
    const val AUTH_CALLBACK_HOST = "auth"
    const val AUTH_CALLBACK_PATH = "/callback"

    val url: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = url.startsWith("https://") &&
            !url.contains("YOUR_PROJECT_REF", ignoreCase = true) &&
            anonKey.isNotBlank() &&
            !anonKey.contains("YOUR_SUPABASE_ANON", ignoreCase = true)

    fun configurationError(): String? = when {
        url.isBlank() || url.contains("YOUR_PROJECT_REF", ignoreCase = true) ->
            "SUPABASE_URL is not configured. Add it in the Secrets panel in AI Studio and rebuild."
        !url.startsWith("https://") ->
            "SUPABASE_URL must start with https://"
        anonKey.isBlank() || anonKey.contains("YOUR_SUPABASE_ANON", ignoreCase = true) ->
            "SUPABASE_ANON_KEY is not configured. Add it in the Secrets panel in AI Studio and rebuild."
        else -> null
    }
}
