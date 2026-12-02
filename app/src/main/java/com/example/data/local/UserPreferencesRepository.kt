package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.RepeatMode
import com.example.data.model.StreamingQuality
import com.example.data.model.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.soreviaDataStore by preferencesDataStore(name = "sorevia_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_FULL_NAME = stringPreferencesKey("user_full_name")
        val USER_AVATAR_URL = stringPreferencesKey("user_avatar_url")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val IS_LOCAL_MODE = booleanPreferencesKey("is_local_mode")
        val OAUTH_CODE_VERIFIER = stringPreferencesKey("oauth_code_verifier")
        val STREAMING_QUALITY = stringPreferencesKey("streaming_quality")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val VOLUME = floatPreferencesKey("volume")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SEARCH_HISTORY = stringPreferencesKey("search_history_joined")
        val SAVED_ALBUMS = stringSetPreferencesKey("saved_albums")
        val FOLLOWED_ARTISTS = stringSetPreferencesKey("followed_artists")
        val HIGH_CONTRAST_GLASS = booleanPreferencesKey("high_contrast_glass")
        val COMPACT_LAYOUT = booleanPreferencesKey("compact_layout")
        val LAST_PLAYED_SONG_ID = stringPreferencesKey("last_played_song_id")
        val LAST_POSITION_MS = androidx.datastore.preferences.core.longPreferencesKey("last_position_ms")
    }

    val userSessionFlow: Flow<UserSession> = context.soreviaDataStore.data.map { prefs ->
        UserSession(
            userId = prefs[Keys.USER_ID].orEmpty(),
            email = prefs[Keys.USER_EMAIL].orEmpty(),
            fullName = prefs[Keys.USER_FULL_NAME] ?: "Pendengar Sorevia",
            avatarUrl = prefs[Keys.USER_AVATAR_URL],
            accessToken = prefs[Keys.ACCESS_TOKEN].orEmpty(),
            refreshToken = prefs[Keys.REFRESH_TOKEN].orEmpty(),
            isLocalMode = prefs[Keys.IS_LOCAL_MODE] ?: false
        )
    }

    val streamingQualityFlow: Flow<StreamingQuality> = context.soreviaDataStore.data.map { prefs ->
        val raw = prefs[Keys.STREAMING_QUALITY] ?: StreamingQuality.HIGH.name
        runCatching { StreamingQuality.valueOf(raw) }.getOrDefault(StreamingQuality.HIGH)
    }

    val shuffleFlow: Flow<Boolean> = context.soreviaDataStore.data.map { it[Keys.SHUFFLE_ENABLED] ?: false }

    val repeatModeFlow: Flow<RepeatMode> = context.soreviaDataStore.data.map { prefs ->
        val raw = prefs[Keys.REPEAT_MODE] ?: RepeatMode.OFF.name
        runCatching { RepeatMode.valueOf(raw) }.getOrDefault(RepeatMode.OFF)
    }

    val volumeFlow: Flow<Float> = context.soreviaDataStore.data.map { it[Keys.VOLUME] ?: 0.9f }

    val autoPlayNextFlow: Flow<Boolean> = context.soreviaDataStore.data.map { it[Keys.AUTO_PLAY_NEXT] ?: true }

    val searchHistoryFlow: Flow<List<String>> = context.soreviaDataStore.data.map { prefs ->
        prefs[Keys.SEARCH_HISTORY]
            .orEmpty()
            .split("||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    val savedAlbumsFlow: Flow<Set<String>> = context.soreviaDataStore.data.map {
        it[Keys.SAVED_ALBUMS] ?: emptySet()
    }

    val followedArtistsFlow: Flow<Set<String>> = context.soreviaDataStore.data.map {
        it[Keys.FOLLOWED_ARTISTS] ?: emptySet()
    }

    val highContrastGlassFlow: Flow<Boolean> = context.soreviaDataStore.data.map {
        it[Keys.HIGH_CONTRAST_GLASS] ?: false
    }

    val compactLayoutFlow: Flow<Boolean> = context.soreviaDataStore.data.map {
        it[Keys.COMPACT_LAYOUT] ?: false
    }

    val lastPlayedFlow: Flow<Pair<String?, Long>> = context.soreviaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_SONG_ID] to (prefs[Keys.LAST_POSITION_MS] ?: 0L)
    }

    suspend fun saveSession(session: UserSession) {
        context.soreviaDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.USER_EMAIL] = session.email
            prefs[Keys.USER_FULL_NAME] = session.fullName
            if (session.avatarUrl != null) {
                prefs[Keys.USER_AVATAR_URL] = session.avatarUrl
            } else {
                prefs.remove(Keys.USER_AVATAR_URL)
            }
            prefs[Keys.ACCESS_TOKEN] = session.accessToken
            prefs[Keys.REFRESH_TOKEN] = session.refreshToken
            prefs[Keys.IS_LOCAL_MODE] = session.isLocalMode
        }
    }

    suspend fun updateFullName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        context.soreviaDataStore.edit { prefs ->
            prefs[Keys.USER_FULL_NAME] = cleaned
        }
    }

    suspend fun clearSession() {
        context.soreviaDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_FULL_NAME)
            prefs.remove(Keys.USER_AVATAR_URL)
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs[Keys.IS_LOCAL_MODE] = false
        }
    }

    suspend fun saveOAuthCodeVerifier(verifier: String) {
        context.soreviaDataStore.edit { it[Keys.OAUTH_CODE_VERIFIER] = verifier }
    }

    suspend fun consumeOAuthCodeVerifier(): String? {
        val current = context.soreviaDataStore.data.first()[Keys.OAUTH_CODE_VERIFIER]
        context.soreviaDataStore.edit { it.remove(Keys.OAUTH_CODE_VERIFIER) }
        return current
    }

    suspend fun setStreamingQuality(quality: StreamingQuality) {
        context.soreviaDataStore.edit { it[Keys.STREAMING_QUALITY] = quality.name }
    }

    suspend fun setShuffle(enabled: Boolean) {
        context.soreviaDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.soreviaDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setVolume(volume: Float) {
        context.soreviaDataStore.edit { it[Keys.VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.soreviaDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun addSearchHistory(query: String) {
        val cleaned = query.trim().replace("||", " ")
        if (cleaned.length < 2) return
        context.soreviaDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]
                .orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(cleaned, ignoreCase = true) }
            val updated = (listOf(cleaned) + current).take(10)
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString("||")
        }
    }

    suspend fun removeSearchHistory(query: String) {
        context.soreviaDataStore.edit { prefs ->
            val updated = prefs[Keys.SEARCH_HISTORY]
                .orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(query.trim(), ignoreCase = true) }
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString("||")
        }
    }

    suspend fun clearSearchHistory() {
        context.soreviaDataStore.edit { it.remove(Keys.SEARCH_HISTORY) }
    }

    suspend fun toggleSavedAlbum(albumTitle: String): Boolean {
        var nextState = false
        context.soreviaDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_ALBUMS]?.toMutableSet() ?: mutableSetOf()
            nextState = if (current.contains(albumTitle)) {
                current.remove(albumTitle)
                false
            } else {
                current.add(albumTitle)
                true
            }
            prefs[Keys.SAVED_ALBUMS] = current
        }
        return nextState
    }

    suspend fun toggleFollowedArtist(artistName: String): Boolean {
        var nextState = false
        context.soreviaDataStore.edit { prefs ->
            val current = prefs[Keys.FOLLOWED_ARTISTS]?.toMutableSet() ?: mutableSetOf()
            nextState = if (current.contains(artistName)) {
                current.remove(artistName)
                false
            } else {
                current.add(artistName)
                true
            }
            prefs[Keys.FOLLOWED_ARTISTS] = current
        }
        return nextState
    }

    suspend fun setHighContrastGlass(enabled: Boolean) {
        context.soreviaDataStore.edit { it[Keys.HIGH_CONTRAST_GLASS] = enabled }
    }

    suspend fun setCompactLayout(enabled: Boolean) {
        context.soreviaDataStore.edit { it[Keys.COMPACT_LAYOUT] = enabled }
    }

    suspend fun saveLastPlayed(songId: String?, positionMs: Long) {
        context.soreviaDataStore.edit { prefs ->
            if (songId.isNullOrBlank()) {
                prefs.remove(Keys.LAST_PLAYED_SONG_ID)
                prefs[Keys.LAST_POSITION_MS] = 0L
            } else {
                prefs[Keys.LAST_PLAYED_SONG_ID] = songId
                prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            }
        }
    }
}
