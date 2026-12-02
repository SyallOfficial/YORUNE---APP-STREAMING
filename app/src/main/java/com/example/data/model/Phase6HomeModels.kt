package com.example.data.model

data class GreetingInfo(
    val timePeriodGreeting: String = "Selamat mendengarkan",
    val displayGreeting: String = "Selamat mendengarkan",
    val dateLabel: String = "",
    val wibTimeLabel: String = ""
)

enum class WeatherMoodBucket(
    val title: String,
    val badge: String,
    val queries: List<String>
) {
    RAINY(
        title = "Nuansa Hujan & Akustik",
        badge = "HUJAN",
        queries = listOf("lagu hujan akustik indonesia tenang", "musik akustik hujan chill")
    ),
    CLEAR_BRIGHT(
        title = "Energi Cerah & Upbeat",
        badge = "CERAH",
        queries = listOf("lagu ceria upbeat hits indonesia", "upbeat pop hits 2026")
    ),
    CLOUDY_COOL(
        title = "Berawan Santai & Indie",
        badge = "BERAWAN",
        queries = listOf("lagu santai indie pop indonesia", "chill vibes playlist")
    ),
    NIGHT_CHILL(
        title = "Malam Dingin & Tenang",
        badge = "MALAM",
        queries = listOf("lagu malam tenang lo-fi akustik", "late night chill R&B")
    )
}

data class BmkgRegion(
    val adm4: String,
    val cityName: String,
    val districtLabel: String,
    val province: String,
    val lat: Double,
    val lon: Double
)

data class WeatherForecastInfo(
    val region: BmkgRegion,
    val conditionDesc: String,
    val temperatureCelsius: Int,
    val humidityPercent: Int?,
    val updatedAtLabel: String,
    val atmosphericPrompt: String,
    val moodBucket: WeatherMoodBucket,
    val iconCode: String? = null,
    val usedDeviceLocation: Boolean = false,
    val fetchedAtWibLabel: String = "",
    val fetchedAtMs: Long = 0L
)

data class WeatherSectionState(
    val isLoading: Boolean = false,
    val forecast: WeatherForecastInfo? = null,
    val songs: List<Song> = emptyList(),
    val selectedRegion: BmkgRegion? = null,
    val hasLocationPermission: Boolean = false,
    val errorMessage: String? = null,
    val isUsingManualFallback: Boolean = true,
    val lastUpdatedWibLabel: String = "",
    val isShowingLastKnown: Boolean = false
)

data class StreakDayStatus(
    val isoDate: String,
    val dayShortLabel: String,
    val dayOfMonth: String,
    val isActive: Boolean,
    val isToday: Boolean
)

data class ListeningStreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastLoginDate: String? = null,
    val loggedInToday: Boolean = false,
    val recentSevenDays: List<StreakDayStatus> = emptyList(),
    val ruleHint: String = "Masuk tiap hari berurutan +1. Terlewat 1 hari penuh kembali ke 0.",
    val statusBadge: String = "Menunggu sinkronisasi",
    val isCloudSynced: Boolean = false,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null
)

data class HomeSectionState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val emptyMessage: String? = null
)

data class SongMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val coverUrl: String? = null,
    val songs: List<Song> = emptyList()
)

data class MusicVideoItem(
    val id: String,
    val title: String,
    val artistName: String,
    val durationMs: Long,
    val thumbnailUrl: String?,
    val watchUrl: String,
    val song: Song
)

data class LivePerformanceItem(
    val id: String,
    val title: String,
    val artistName: String,
    val performanceTag: String,
    val durationMs: Long,
    val coverUrl: String?,
    val song: Song
)

data class MoodCategory(
    val id: String,
    val name: String,
    val description: String,
    val queries: List<String>,
    val emblemTag: String
)

data class GenreCategory(
    val id: String,
    val name: String,
    val description: String,
    val queries: List<String>,
    val emblemTag: String
)

enum class DiscoveryDetailKind {
    MIX,
    MOOD,
    GENRE
}

data class DiscoveryDetailModalState(
    val kind: DiscoveryDetailKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val coverUrl: String? = null,
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val nextPageIndex: Int = 0,
    val targetCount: Int = 30,
    val errorMessage: String? = null,
    val selectedMood: MoodCategory? = null,
    val selectedGenre: GenreCategory? = null
)
