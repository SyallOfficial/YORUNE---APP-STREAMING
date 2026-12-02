package com.example.data.remote

import com.example.BuildConfig
import java.net.URI
import java.net.URLEncoder

object SoreviaApiConfig {
    const val DEFAULT_BASE_URL = "https://malz-official.com/music/api.php?endpoint="
    const val DEFAULT_AUDIO_BASE_URL = "https://malz-official.com/music"

    val baseUrl: String
        get() = BuildConfig.SOREVIA_API_BASE_URL
            .trim()
            .ifBlank { DEFAULT_BASE_URL }

    fun buildEndpointUrl(
        action: String,
        params: Map<String, String> = emptyMap(),
        base: String = baseUrl
    ): String {
        val cleanBase = base.trim().ifBlank { DEFAULT_BASE_URL }
        val cleanAction = action.trim().trimStart('=', '&', '?')
        val sb = StringBuilder(cleanBase).append(cleanAction)
        params.forEach { (key, value) ->
            if (value.isNotBlank()) {
                sb.append('&')
                    .append(encodeParam(key))
                    .append('=')
                    .append(encodeParam(value))
            }
        }
        return sb.toString()
    }

    fun buildAudioFallbackUrl(
        videoId: String,
        base: String = baseUrl
    ): String {
        val encodedId = encodeParam(videoId.trim())
        val audioBase = resolveAudioBaseUrl(base)
        return "$audioBase/audio?id=$encodedId"
    }

    private fun resolveAudioBaseUrl(base: String): String {
        val cleanBase = base.trim().ifBlank { DEFAULT_BASE_URL }
        val uri = runCatching { URI(cleanBase) }.getOrNull() ?: return DEFAULT_AUDIO_BASE_URL
        val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: return DEFAULT_AUDIO_BASE_URL
        val authority = uri.rawAuthority?.takeIf { it.isNotBlank() } ?: return DEFAULT_AUDIO_BASE_URL
        val rawPath = uri.rawPath.orEmpty().trimEnd('/')
        val parentPath = when {
            rawPath.endsWith("/api.php", ignoreCase = true) -> rawPath.removeSuffix("/api.php")
            rawPath.endsWith("/endpoint=", ignoreCase = true) -> rawPath.removeSuffix("/endpoint=")
            rawPath.endsWith("/endpoint", ignoreCase = true) -> rawPath.removeSuffix("/endpoint")
            rawPath.isNotBlank() && rawPath.contains('.') -> rawPath.substringBeforeLast('/', "")
            else -> rawPath
        }.trimEnd('/')
        return "$scheme://$authority$parentPath"
    }

    private fun encodeParam(value: String): String {
        return URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
    }
}
