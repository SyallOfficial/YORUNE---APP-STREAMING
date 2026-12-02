package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.domain.SearchHistorySanitizer
import com.example.data.model.RepeatMode
import com.example.data.model.StreamingQuality
import com.example.data.model.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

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
        val BMKG_ADM4 = stringPreferencesKey("bmkg_adm4")
        val BMKG_CITY_LABEL = stringPreferencesKey("bmkg_city_label")
        val BMKG_USE_GPS = booleanPreferencesKey("bmkg_use_gps")
        val STREAK_OWNER_KEY = stringPreferencesKey("streak_owner_key")
        val STREAK_CURRENT = androidx.datastore.preferences.core.intPreferencesKey("streak_current")
        val STREAK_LONGEST = androidx.datastore.preferences.core.intPreferencesKey("streak_longest")
        val STREAK_LAST_LOGIN_DATE = stringPreferencesKey("streak_last_login_date")
        val STREAK_ACTIVITY_DATES = stringPreferencesKey("streak_activity_dates_joined")
    }

    data class StoredBmkgPreference(
        val adm4: String = "",
        val cityLabel: String = "",
        val useGps: Boolean = true
    )

    data class StoredStreakSnapshot(
        val ownerKey: String = "",
        val currentStreak: Int = 0,
        val longestStreak: Int = 0,
        val lastLoginDate: String? = null,
        val activityDates: Set<String> = emptySet()
    )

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
        decodeSearchHistory(prefs[Keys.SEARCH_HISTORY].orEmpty())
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

    val bmkgPreferenceFlow: Flow<StoredBmkgPreference> = context.soreviaDataStore.data.map { prefs ->
        StoredBmkgPreference(
            adm4 = prefs[Keys.BMKG_ADM4].orEmpty(),
            cityLabel = prefs[Keys.BMKG_CITY_LABEL].orEmpty(),
            useGps = prefs[Keys.BMKG_USE_GPS] ?: true
        )
    }

    val streakSnapshotFlow: Flow<StoredStreakSnapshot> = context.soreviaDataStore.data.map { prefs ->
        StoredStreakSnapshot(
            ownerKey = prefs[Keys.STREAK_OWNER_KEY].orEmpty(),
            currentStreak = (prefs[Keys.STREAK_CURRENT] ?: 0).coerceAtLeast(0),
            longestStreak = (prefs[Keys.STREAK_LONGEST] ?: 0).coerceAtLeast(0),
            lastLoginDate = prefs[Keys.STREAK_LAST_LOGIN_DATE]?.takeIf { it.isNotBlank() },
            activityDates = prefs[Keys.STREAK_ACTIVITY_DATES]
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        )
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
        val cleaned = SearchHistorySanitizer.sanitize(query) ?: return
        context.soreviaDataStore.edit { prefs ->
            val current = decodeSearchHistory(prefs[Keys.SEARCH_HISTORY].orEmpty())
            val updated = SearchHistorySanitizer.mergeOrderedHistory(
                primary = listOf(cleaned),
                secondary = current,
                maxItems = MAX_SEARCH_HISTORY_ITEMS
            )
            prefs[Keys.SEARCH_HISTORY] = encodeSearchHistory(updated)
        }
    }

    suspend fun removeSearchHistory(query: String) {
        val targetKey = SearchHistorySanitizer.normalizeKey(query) ?: query.trim().lowercase()
        context.soreviaDataStore.edit { prefs ->
            val updated = decodeSearchHistory(prefs[Keys.SEARCH_HISTORY].orEmpty())
                .filterNot { it.trim().lowercase() == targetKey }
            prefs[Keys.SEARCH_HISTORY] = encodeSearchHistory(updated)
        }
    }

    suspend fun replaceSearchHistory(items: List<String>) {
        val sanitized = SearchHistorySanitizer.mergeOrderedHistory(
            primary = items,
            maxItems = MAX_SEARCH_HISTORY_ITEMS
        )
        context.soreviaDataStore.edit { prefs ->
            if (sanitized.isEmpty()) {
                prefs.remove(Keys.SEARCH_HISTORY)
            } else {
                prefs[Keys.SEARCH_HISTORY] = encodeSearchHistory(sanitized)
            }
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

    suspend fun saveBmkgCityPreference(adm4: String, cityLabel: String, useGps: Boolean) {
        context.soreviaDataStore.edit { prefs ->
            prefs[Keys.BMKG_ADM4] = adm4
            prefs[Keys.BMKG_CITY_LABEL] = cityLabel
            prefs[Keys.BMKG_USE_GPS] = useGps
        }
    }

    suspend fun setBmkgUseGps(useGps: Boolean) {
        context.soreviaDataStore.edit { prefs ->
            prefs[Keys.BMKG_USE_GPS] = useGps
        }
    }

    suspend fun saveStreakSnapshot(snapshot: StoredStreakSnapshot) {
        context.soreviaDataStore.edit { prefs ->
            prefs[Keys.STREAK_OWNER_KEY] = snapshot.ownerKey
            prefs[Keys.STREAK_CURRENT] = snapshot.currentStreak.coerceAtLeast(0)
            prefs[Keys.STREAK_LONGEST] = snapshot.longestStreak.coerceAtLeast(0)
            if (snapshot.lastLoginDate.isNullOrBlank()) {
                prefs.remove(Keys.STREAK_LAST_LOGIN_DATE)
            } else {
                prefs[Keys.STREAK_LAST_LOGIN_DATE] = snapshot.lastLoginDate
            }
            val cleanedDates = snapshot.activityDates
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .sorted()
                .takeLast(14)
            prefs[Keys.STREAK_ACTIVITY_DATES] = cleanedDates.joinToString(",")
        }
    }

    private fun decodeSearchHistory(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val parsed = if (raw.trimStart().startsWith("[")) {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(arr.optString(i))
                    }
                }
            }.getOrElse { emptyList() }
        } else {
            raw.split("||")
        }
        return SearchHistorySanitizer.mergeOrderedHistory(
            primary = parsed,
            maxItems = MAX_SEARCH_HISTORY_ITEMS
        )
    }

    private fun encodeSearchHistory(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    companion object {
        const val MAX_SEARCH_HISTORY_ITEMS = 15
    }
}
