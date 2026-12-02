package com.example.data.remote

import android.net.Uri
import android.util.Base64
import com.example.data.model.UserSession
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class SupabaseUserDto(
    val id: String = "",
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "user") val user: SupabaseUserDto? = null
)

sealed class AuthResult {
    data class Success(val session: UserSession, val message: String? = null) : AuthResult()
    data class PendingEmailVerification(val email: String, val message: String) : AuthResult()
    data class Failure(val message: String) : AuthResult()
}

class SupabaseAuthService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val authAdapter = moshi.adapter(SupabaseAuthResponse::class.java)
    private val userAdapter = moshi.adapter(SupabaseUserDto::class.java)

    suspend fun signInWithEmail(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext AuthResult.Failure(
                "Supabase belum dikonfigurasi. Isi SUPABASE_URL dan SUPABASE_ANON_KEY di panel Secrets atau gunakan Mode Lokal."
            )
        }
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }.toString()

        executeAuthRequest(
            endpoint = "${SupabaseConfig.baseUrl}/auth/v1/token?grant_type=password",
            jsonBody = payload
        )
    }

    suspend fun signUpWithEmail(
        fullName: String,
        email: String,
        password: String
    ): AuthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext AuthResult.Failure(
                "Supabase belum dikonfigurasi. Isi SUPABASE_URL dan SUPABASE_ANON_KEY di panel Secrets atau gunakan Mode Lokal."
            )
        }
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("data", JSONObject().apply {
                put("full_name", fullName.trim())
            })
        }.toString()

        val request = Request.Builder()
            .url("${SupabaseConfig.baseUrl}/auth/v1/signup")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AuthResult.Failure(parseErrorMessage(body, response.code))
                }
                val parsed = authAdapter.fromJson(body)
                val token = parsed?.accessToken
                val user = parsed?.user
                if (!token.isNullOrBlank() && user != null && user.id.isNotBlank()) {
                    AuthResult.Success(mapUserSession(user, token, parsed.refreshToken.orEmpty()))
                } else {
                    AuthResult.PendingEmailVerification(
                        email = email.trim(),
                        message = "Pendaftaran berhasil. Periksa kotak masuk email untuk verifikasi akun sebelum masuk."
                    )
                }
            }
        }.getOrElse { error ->
            AuthResult.Failure(error.localizedMessage ?: "Gagal terhubung ke server autentikasi.")
        }
    }

    fun buildGoogleOAuthUrl(codeVerifier: String): Uri? {
        if (!SupabaseConfig.isConfigured) return null
        val challenge = sha256Base64Url(codeVerifier)
        return Uri.parse("${SupabaseConfig.baseUrl}/auth/v1/authorize")
            .buildUpon()
            .appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", SupabaseConfig.REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build()
    }

    suspend fun handleOAuthCallback(uri: Uri, savedCodeVerifier: String?): AuthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext AuthResult.Failure("Konfigurasi Supabase belum tersedia.")
        }

        val errorDescription = uri.getQueryParameter("error_description")
            ?: parseFragmentParam(uri.fragment, "error_description")
            ?: uri.getQueryParameter("error")
        if (!errorDescription.isNullOrBlank()) {
            return@withContext AuthResult.Failure(Uri.decode(errorDescription))
        }

        // Case 1: PKCE Authorization Code
        val authCode = uri.getQueryParameter("code")
        if (!authCode.isNullOrBlank()) {
            val verifier = savedCodeVerifier.orEmpty()
            if (verifier.isBlank()) {
                return@withContext AuthResult.Failure("Sesi OAuth kedaluwarsa. Silakan ulangi login Google.")
            }
            val payload = JSONObject().apply {
                put("auth_code", authCode)
                put("code_verifier", verifier)
            }.toString()
            return@withContext executeAuthRequest(
                endpoint = "${SupabaseConfig.baseUrl}/auth/v1/token?grant_type=pkce",
                jsonBody = payload
            )
        }

        // Case 2: Implicit Grant Fragment (#access_token=...&refresh_token=...)
        val fragment = uri.fragment.orEmpty()
        val accessToken = parseFragmentParam(fragment, "access_token")
        val refreshToken = parseFragmentParam(fragment, "refresh_token").orEmpty()
        if (!accessToken.isNullOrBlank()) {
            return@withContext fetchCurrentUser(accessToken, refreshToken)
        }

        AuthResult.Failure("Callback login Google tidak membawa token sesi yang valid.")
    }

    suspend fun refreshSession(refreshToken: String): AuthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || refreshToken.isBlank()) {
            return@withContext AuthResult.Failure("Token penyegaran tidak tersedia.")
        }
        val payload = JSONObject().apply {
            put("refresh_token", refreshToken)
        }.toString()
        executeAuthRequest(
            endpoint = "${SupabaseConfig.baseUrl}/auth/v1/token?grant_type=refresh_token",
            jsonBody = payload
        )
    }

    suspend fun fetchCurrentUser(accessToken: String, refreshToken: String): AuthResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) {
            return@withContext AuthResult.Failure("Sesi tidak valid.")
        }
        val request = Request.Builder()
            .url("${SupabaseConfig.baseUrl}/auth/v1/user")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AuthResult.Failure(parseErrorMessage(body, response.code))
                }
                val user = userAdapter.fromJson(body)
                    ?: return@withContext AuthResult.Failure("Gagal membaca profil pengguna.")
                AuthResult.Success(mapUserSession(user, accessToken, refreshToken))
            }
        }.getOrElse { error ->
            AuthResult.Failure(error.localizedMessage ?: "Gagal mengambil data akun.")
        }
    }

    suspend fun signOut(accessToken: String) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val request = Request.Builder()
            .url("${SupabaseConfig.baseUrl}/auth/v1/logout")
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .post("{}".toRequestBody(jsonMediaType))
            .build()
        runCatching { client.newCall(request).execute().close() }
    }

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun executeAuthRequest(endpoint: String, jsonBody: String): AuthResult {
        val request = Request.Builder()
            .url(endpoint)
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Content-Type", "application/json")
            .post(jsonBody.toRequestBody(jsonMediaType))
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use AuthResult.Failure(parseErrorMessage(body, response.code))
                }
                val parsed = authAdapter.fromJson(body)
                val token = parsed?.accessToken
                val user = parsed?.user
                if (!token.isNullOrBlank() && user != null && user.id.isNotBlank()) {
                    AuthResult.Success(mapUserSession(user, token, parsed.refreshToken.orEmpty()))
                } else {
                    AuthResult.Failure("Respons autentikasi dari Supabase tidak lengkap.")
                }
            }
        }.getOrElse { error ->
            AuthResult.Failure(error.localizedMessage ?: "Tidak dapat terhubung ke server Supabase.")
        }
    }

    private fun mapUserSession(
        user: SupabaseUserDto,
        accessToken: String,
        refreshToken: String
    ): UserSession {
        val metaName = user.userMetadata?.get("full_name")?.toString()
            ?: user.userMetadata?.get("name")?.toString()
        val avatar = user.userMetadata?.get("avatar_url")?.toString()
            ?: user.userMetadata?.get("picture")?.toString()
        val fallbackName = user.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "Pendengar Sorevia"
        return UserSession(
            userId = user.id,
            email = user.email.orEmpty(),
            fullName = metaName?.takeIf { it.isNotBlank() } ?: fallbackName,
            avatarUrl = avatar,
            accessToken = accessToken,
            refreshToken = refreshToken,
            isLocalMode = false
        )
    }

    private fun parseErrorMessage(raw: String, code: Int): String {
        val parsedMsg = runCatching {
            val obj = JSONObject(raw)
            obj.optString("msg").ifBlank {
                obj.optString("error_description").ifBlank {
                    obj.optString("message").ifBlank { obj.optString("error") }
                }
            }
        }.getOrNull()
        return when {
            parsedMsg?.contains("Invalid login credentials", ignoreCase = true) == true ->
                "Email atau kata sandi tidak sesuai."
            parsedMsg?.contains("Email not confirmed", ignoreCase = true) == true ->
                "Email belum diverifikasi. Periksa kotak masuk Anda."
            parsedMsg?.contains("User already registered", ignoreCase = true) == true ->
                "Email sudah terdaftar. Silakan masuk."
            !parsedMsg.isNullOrBlank() -> parsedMsg
            else -> "Permintaan ditolak server (HTTP $code)."
        }
    }

    private fun parseFragmentParam(fragment: String?, key: String): String? {
        if (fragment.isNullOrBlank()) return null
        return fragment.split("&")
            .mapNotNull { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2 && parts[0] == key) Uri.decode(parts[1]) else null
            }
            .firstOrNull()
    }

    private fun sha256Base64Url(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
