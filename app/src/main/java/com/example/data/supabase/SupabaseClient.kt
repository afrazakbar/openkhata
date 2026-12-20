package com.example.data.supabase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Native Kotlin HTTP client for Supabase GoTrue Auth v1 & PostgREST v1 APIs.
 * - Uses BuildConfig.SUPABASE_URL and BuildConfig.SUPABASE_ANON_KEY exclusively.
 * - Never logs passwords, tokens, or API keys.
 * - Requires live network connectivity and throws explicit SupabaseException on failure.
 */
class SupabaseClient(private val context: Context) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun ensureConfiguredAndOnline() {
        SupabaseConfig.configurationError()?.let { msg ->
            throw SupabaseException(userMessage = msg, isNetworkError = false)
        }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        if (!connected) {
            throw SupabaseException(
                userMessage = "No internet connection. OpenKhata requires an active connection to Supabase.",
                isNetworkError = true,
            )
        }
    }

    private fun executeRequest(request: Request): Pair<Int, String> {
        return try {
            httpClient.newCall(request).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        } catch (e: UnknownHostException) {
            throw SupabaseException(
                userMessage = "Cannot reach Supabase server. Check your internet connection and SUPABASE_URL.",
                isNetworkError = true,
                cause = e,
            )
        } catch (e: SocketTimeoutException) {
            throw SupabaseException(
                userMessage = "Request timed out. Please retry when your connection is stable.",
                isNetworkError = true,
                cause = e,
            )
        } catch (e: IOException) {
            throw SupabaseException(
                userMessage = "Network error communicating with Supabase. Please retry.",
                isNetworkError = true,
                cause = e,
            )
        }
    }

    private fun parseError(code: Int, body: String, fallback: String): SupabaseException {
        val json = runCatching { JSONObject(body) }.getOrNull()
        val rawCode = json?.optString("error_code")?.ifBlank { null }
            ?: json?.optString("code")?.ifBlank { null }
            ?: json?.optString("error")?.ifBlank { null }
        val rawMsg = json?.optString("msg")?.ifBlank { null }
            ?: json?.optString("error_description")?.ifBlank { null }
            ?: json?.optString("message")?.ifBlank { null }
            ?: fallback

        val friendly = when {
            rawCode == "invalid_credentials" || rawMsg.contains("Invalid login credentials", true) ->
                "Invalid email or password."
            rawCode == "email_not_confirmed" || rawMsg.contains("Email not confirmed", true) ->
                "Please verify your email address before signing in."
            rawCode == "user_already_exists" || rawMsg.contains("User already registered", true) ->
                "An account with this email already exists. Try signing in instead."
            rawCode == "over_email_send_rate_limit" || code == 429 ->
                "Too many requests. Please wait a moment and try again."
            rawCode == "weak_password" ->
                "Password does not meet security requirements. Use at least 8 characters with letters and numbers."
            rawCode == "PGRST205" || rawMsg.contains("Could not find the table", true) ->
                "Supabase tables are missing. Run supabase/migrations/0001_openkhata_cloud_schema.sql in your SQL Editor."
            rawCode == "42501" ->
                "Access denied by Row Level Security policy. Confirm you are signed in with a valid business membership."
            code == 401 -> "Your session has expired. Please sign in again."
            else -> rawMsg
        }
        return SupabaseException(
            userMessage = friendly,
            statusCode = code,
            errorCode = rawCode,
            isUnauthorized = code == 401,
        )
    }

    private fun parseSession(obj: JSONObject): SupabaseSession? {
        val accessToken = obj.optString("access_token")
        if (accessToken.isBlank()) return null
        val refreshToken = obj.optString("refresh_token")
        val expiresIn = obj.optLong("expires_in", 3600L)
        val expiresAt = obj.optLong("expires_at", (System.currentTimeMillis() / 1000L) + expiresIn)
        val user = obj.optJSONObject("user") ?: return null
        val uid = user.optString("id")
        if (uid.isBlank()) return null
        val meta = user.optJSONObject("user_metadata")
        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochSec = expiresAt,
            userId = uid,
            email = user.optString("email"),
            fullName = meta?.optString("full_name").orEmpty(),
        )
    }

    // ==================== AUTH (GoTrue v1) ====================

    suspend fun signInWithPassword(email: String, password: String): SupabaseSession = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/token?grant_type=password")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Sign in failed.")
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: throw SupabaseException("Invalid response from authentication server.")
        parseSession(json) ?: throw SupabaseException("No session returned by Supabase.")
    }

    suspend fun signUp(fullName: String, email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val cleanEmail = email.trim()
        val payload = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
            put("data", JSONObject().apply { put("full_name", fullName.trim()) })
        }.toString()
        val redirectParam = java.net.URLEncoder.encode(SupabaseConfig.AUTH_REDIRECT_URI, "UTF-8")
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/signup?redirect_to=$redirectParam")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Could not create account.")
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: throw SupabaseException("Invalid response from signup server.")
        val session = parseSession(json)
        if (session != null) {
            AuthResult.Authenticated(session)
        } else {
            // Supabase returns user object without session when email confirmation is required
            val identities = json.optJSONArray("identities")
            if (identities != null && identities.length() == 0) {
                throw SupabaseException("An account with this email already exists. Try signing in.")
            }
            AuthResult.EmailConfirmationRequired(cleanEmail)
        }
    }

    suspend fun resendConfirmation(email: String) = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val payload = JSONObject().apply {
            put("type", "signup")
            put("email", email.trim())
        }.toString()
        val redirectParam = java.net.URLEncoder.encode(SupabaseConfig.AUTH_REDIRECT_URI, "UTF-8")
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/resend?redirect_to=$redirectParam")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Could not resend confirmation email.")
    }

    suspend fun refreshSession(refreshToken: String): SupabaseSession = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val payload = JSONObject().apply { put("refresh_token", refreshToken) }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/token?grant_type=refresh_token")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Session expired. Please sign in again.")
        val json = JSONObject(body)
        parseSession(json) ?: throw SupabaseException("Invalid refreshed session.", isUnauthorized = true)
    }

    suspend fun getUser(accessToken: String): SupabaseSession = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/user")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Could not validate session.")
        val user = JSONObject(body)
        val meta = user.optJSONObject("user_metadata")
        SupabaseSession(
            accessToken = accessToken,
            refreshToken = "",
            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + 3600L,
            userId = user.getString("id"),
            email = user.optString("email"),
            fullName = meta?.optString("full_name").orEmpty(),
        )
    }

    suspend fun sendPasswordRecovery(email: String) = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val payload = JSONObject().apply { put("email", email.trim()) }.toString()
        val redirectParam = java.net.URLEncoder.encode(SupabaseConfig.AUTH_REDIRECT_URI, "UTF-8")
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/recover?redirect_to=$redirectParam")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Could not send password reset email.")
    }

    suspend fun updatePassword(accessToken: String, newPassword: String) = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val payload = JSONObject().apply { put("password", newPassword) }.toString()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/auth/v1/user")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .put(payload.toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Could not update password.")
    }

    suspend fun signOut(accessToken: String) = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${SupabaseConfig.url}/auth/v1/logout")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("".toRequestBody(jsonMediaType))
                .build()
            executeRequest(req)
        }
    }

    // ==================== POSTGREST v1 ====================

    suspend fun restSelect(
        accessToken: String,
        table: String,
        query: String = "",
    ): JSONArray = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val suffix = if (query.isBlank()) "" else "?$query"
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/$table$suffix")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Failed to load $table from Supabase.")
        if (body.isBlank()) JSONArray() else JSONArray(body)
    }

    suspend fun restInsertReturning(
        accessToken: String,
        table: String,
        payload: JSONObject,
    ): JSONObject = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/$table")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Prefer", "return=representation")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Failed to save to $table.")
        val arr = JSONArray(body)
        if (arr.length() == 0) throw SupabaseException("No row returned after insert into $table.")
        arr.getJSONObject(0)
    }

    suspend fun restInsertBatch(
        accessToken: String,
        table: String,
        rows: JSONArray,
    ): JSONArray = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        if (rows.length() == 0) return@withContext JSONArray()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/$table")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Prefer", "return=representation")
            .post(rows.toString().toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Failed to save records to $table.")
        if (body.isBlank()) JSONArray() else JSONArray(body)
    }

    suspend fun restUpdate(
        accessToken: String,
        table: String,
        filterQuery: String,
        payload: JSONObject,
    ): JSONArray = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/$table?$filterQuery")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Prefer", "return=representation")
            .patch(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Failed to update $table.")
        if (body.isBlank()) JSONArray() else JSONArray(body)
    }

    suspend fun restDelete(
        accessToken: String,
        table: String,
        filterQuery: String,
    ) = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/$table?$filterQuery")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Failed to delete from $table.")
    }

    suspend fun restRpcRaw(
        accessToken: String,
        functionName: String,
        args: JSONObject,
    ): String = withContext(Dispatchers.IO) {
        ensureConfiguredAndOnline()
        val req = Request.Builder()
            .url("${SupabaseConfig.url}/rest/v1/rpc/$functionName")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .post(args.toString().toRequestBody(jsonMediaType))
            .build()
        val (code, body) = executeRequest(req)
        if (code !in 200..299) throw parseError(code, body, "Supabase RPC $functionName failed.")
        body
    }
}
