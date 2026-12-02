package com.example.ui.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.data.domain.HomeDiscoveryEngine
import com.example.data.domain.StreakCalculator
import com.example.data.model.BmkgRegion
import com.example.data.model.DiscoveryDetailKind
import com.example.data.model.DiscoveryDetailModalState
import com.example.data.model.GenreCategory
import com.example.data.model.HomeSectionState
import com.example.data.model.ListeningStreakState
import com.example.data.model.LivePerformanceItem
import com.example.data.model.MoodCategory
import com.example.data.model.MusicVideoItem
import com.example.data.model.Song
import com.example.data.model.SongMix
import com.example.data.model.UserSession
import com.example.data.model.WeatherSectionState
import com.example.data.remote.BmkgWeatherService
import com.example.data.repository.SoreviaRepository
import com.example.data.domain.WibTimeUtils
import com.example.data.local.UserPreferencesRepository.StoredStreakSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class CoverRemixTrack(
    val song: Song,
    val tag: String
)

data class Phase6DiscoverySectionsState(
    val trending: HomeSectionState<Song> = HomeSectionState(isLoading = true),
    val coversRemixes: HomeSectionState<CoverRemixTrack> = HomeSectionState(isLoading = true),
    val indonesiaHits: HomeSectionState<Song> = HomeSectionState(isLoading = true),
    val newReleases: HomeSectionState<Song> = HomeSectionState(isLoading = true),
    val musicVideos: HomeSectionState<MusicVideoItem> = HomeSectionState(isLoading = true),
    val livePerformances: HomeSectionState<LivePerformanceItem> = HomeSectionState(isLoading = true)
)

data class Phase6UiSlice(
    val weather: WeatherSectionState = WeatherSectionState(),
    val streak: ListeningStreakState = ListeningStreakState(),
    val sections: Phase6DiscoverySectionsState = Phase6DiscoverySectionsState(),
    val showCityPickerModal: Boolean = false,
    val discoveryDetailModal: DiscoveryDetailModalState? = null
)

private data class CachedCategorySongs(
    val songs: List<Song>,
    val nextQueryIndex: Int,
    val hasMoreQueries: Boolean,
    val cachedAtMs: Long
)

class Phase6HomeCoordinator(
    private val context: Context,
    private val repository: SoreviaRepository,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean
) {
    private val _slice = MutableStateFlow(Phase6UiSlice())
    val slice: StateFlow<Phase6UiSlice> = _slice.asStateFlow()

    private val categoryCache = ConcurrentHashMap<String, CachedCategorySongs>()
    private var weatherJob: Job? = null
    private var periodicWeatherJob: Job? = null
    private var discoveryLoadStarted = false
    private var detailJob: Job? = null
    private var lastSyncedWibDate: String = WibTimeUtils.todayIsoWib()

    fun observeInitialCachedStreak() {
        scope.launch {
            repository.streakSnapshotFlow.collect { snapshot ->
                applyStreakSnapshotForDate(snapshot, WibTimeUtils.todayIsoWib())
            }
        }
    }

    fun onWibClockTick(session: UserSession, nowMs: Long) {
        val currentIso = WibTimeUtils.todayIsoWib(nowMs)
        if (currentIso != lastSyncedWibDate) {
            lastSyncedWibDate = currentIso
            scope.launch {
                val snapshot = repository.streakSnapshotFlow.first()
                applyStreakSnapshotForDate(snapshot, currentIso)
                if (session.hasActiveAccess) {
                    syncDailyStreak(session)
                }
            }
        }
    }

    private fun applyStreakSnapshotForDate(
        snapshot: StoredStreakSnapshot,
        today: String
    ) {
                val eval = StreakCalculator.evaluateDisplayStatus(
                    currentStreak = snapshot.currentStreak,
                    longestStreak = snapshot.longestStreak,
                    lastLoginDate = snapshot.lastLoginDate,
                    todayIso = today
                )
                val sevenDays = StreakCalculator.buildLastSevenDays(snapshot.activityDates, today)
                val badge = when {
                    eval.loggedInToday -> "Aktif hari ini"
                    eval.streakBrokenBeforeLogin -> "Streak terputus • Masuk untuk mulai lagi"
                    snapshot.lastLoginDate == null -> "Belum tercatat"
                    else -> "Masuk hari ini untuk lanjutkan"
                }
                _slice.update { cur ->
                    // Do not clobber active cloud-sync metadata if already synced on same date
                    val keepCloud = cur.streak.isCloudSynced && cur.streak.lastLoginDate == snapshot.lastLoginDate
                    cur.copy(
                        streak = cur.streak.copy(
                            currentStreak = eval.effectiveCurrentStreak,
                            longestStreak = eval.longestStreak,
                            lastLoginDate = snapshot.lastLoginDate,
                            loggedInToday = eval.loggedInToday,
                            recentSevenDays = sevenDays,
                            statusBadge = if (cur.streak.isSyncing) "Menyinkronkan..." else badge,
                            isCloudSynced = keepCloud
                        )
                    )
                }
    }

    fun syncDailyStreak(session: UserSession) {
        if (!session.hasActiveAccess) return
        val today = StreakCalculator.todayIso()
        scope.launch {
            _slice.update { it.copy(streak = it.streak.copy(isSyncing = true, errorMessage = null)) }
            val outcome = repository.syncDailyLoginStreak(session, today)
            val days = StreakCalculator.buildLastSevenDays(outcome.activityDates, today)
            val badge = when {
                outcome.isCloudSynced -> "Aktif hari ini • Tersinkron Supabase"
                session.isSignedIn && outcome.errorMessage != null -> "Aktif hari ini • Tersimpan lokal"
                session.isLocalMode -> "Aktif hari ini • Mode Lokal"
                else -> "Aktif hari ini"
            }
            _slice.update {
                it.copy(
                    streak = it.streak.copy(
                        currentStreak = outcome.currentStreak,
                        longestStreak = outcome.longestStreak,
                        lastLoginDate = outcome.lastLoginDate,
                        loggedInToday = outcome.loggedInToday,
                        recentSevenDays = days,
                        statusBadge = badge,
                        isCloudSynced = outcome.isCloudSynced,
                        isSyncing = false,
                        errorMessage = if (session.isSignedIn && !outcome.isCloudSynced) outcome.errorMessage else null
                    )
                )
            }
        }
    }

    fun initializeHomeDiscovery(forceRefresh: Boolean = false) {
        startPeriodicWeatherRefresh()
        if (discoveryLoadStarted && !forceRefresh) return
        discoveryLoadStarted = true

        loadWeatherSection(forceRefresh = forceRefresh)
        if (!isOnline()) {
            markSectionsOfflineFallback()
            return
        }
        loadTrendingSection()
        loadIndonesiaHitsSection()
        loadNewReleasesSection()
        loadCoversRemixesSection()
        loadMusicVideosSection()
        loadLivePerformancesSection()
    }

    private fun startPeriodicWeatherRefresh() {
        if (periodicWeatherJob?.isActive == true) return
        periodicWeatherJob = scope.launch {
            while (isActive) {
                delay(WEATHER_PERIODIC_REFRESH_MS)
                if (isOnline()) {
                    loadWeatherSection(forceRefresh = true)
                }
            }
        }
    }

    fun loadWeatherSection(forceRefresh: Boolean = false) {
        weatherJob?.cancel()
        weatherJob = scope.launch {
            val pref = repository.bmkgPreferenceFlow.first()
            val hasPerm = hasCoarseLocationPermission()
            val savedRegion = if (pref.adm4.isNotBlank()) BmkgWeatherService.findByAdm4(pref.adm4) else null

            var usedGps = false
            val targetRegion: BmkgRegion = when {
                pref.useGps && hasPerm -> {
                    val detected = resolveRegionFromDeviceLocation()
                    if (detected != null) {
                        usedGps = true
                        detected
                    } else {
                        savedRegion ?: BmkgWeatherService.DEFAULT_REGION
                    }
                }
                savedRegion != null -> savedRegion
                else -> BmkgWeatherService.DEFAULT_REGION
            }

            _slice.update {
                it.copy(
                    weather = it.weather.copy(
                        isLoading = true,
                        selectedRegion = targetRegion,
                        hasLocationPermission = hasPerm,
                        errorMessage = null,
                        isUsingManualFallback = !usedGps
                    )
                )
            }

            if (!isOnline()) {
                _slice.update { cur ->
                    val existing = cur.weather.forecast
                    if (existing == null) {
                        cur.copy(
                            weather = cur.weather.copy(
                                isLoading = false,
                                forecast = null,
                                songs = emptyList(),
                                errorMessage = WEATHER_UNAVAILABLE_MESSAGE,
                                isShowingLastKnown = false
                            )
                        )
                    } else {
                        cur.copy(
                            weather = cur.weather.copy(
                                isLoading = false,
                                isShowingLastKnown = true,
                                errorMessage = "Offline • Menampilkan data BMKG terakhir (${existing.fetchedAtWibLabel})."
                            )
                        )
                    }
                }
                return@launch
            }

            val forecastResult = repository.fetchBmkgWeatherForecast(
                region = targetRegion,
                usedDeviceLocation = usedGps,
                forceRefresh = forceRefresh
            )

            forecastResult.onSuccess { forecast ->
                _slice.update {
                    it.copy(
                        weather = it.weather.copy(
                            isLoading = false,
                            forecast = forecast,
                            selectedRegion = forecast.region,
                            errorMessage = null,
                            isUsingManualFallback = !usedGps,
                            lastUpdatedWibLabel = forecast.fetchedAtWibLabel,
                            isShowingLastKnown = false
                        )
                    )
                }
                val weatherSongsRes = repository.fetchDiscoverySongs(
                    queries = forecast.moodBucket.queries.take(1),
                    defaultGenre = forecast.moodBucket.title,
                    markPopular = false
                )
                weatherSongsRes.onSuccess { songs ->
                    _slice.update {
                        it.copy(weather = it.weather.copy(songs = songs.take(10)))
                    }
                }.onFailure {
                    _slice.update {
                        it.copy(weather = it.weather.copy(songs = emptyList()))
                    }
                }
            }.onFailure {
                _slice.update { cur ->
                    val existing = cur.weather.forecast
                    val regionChanged = existing != null && existing.region.adm4 != targetRegion.adm4
                    if (existing == null || regionChanged) {
                        cur.copy(
                            weather = cur.weather.copy(
                                isLoading = false,
                                forecast = null,
                                songs = emptyList(),
                                lastUpdatedWibLabel = "",
                                isShowingLastKnown = false,
                                errorMessage = WEATHER_UNAVAILABLE_MESSAGE
                            )
                        )
                    } else {
                        cur.copy(
                            weather = cur.weather.copy(
                                isLoading = false,
                                isShowingLastKnown = true,
                                errorMessage = "Gagal memperbarui cuaca • Terakhir diperbarui ${existing.fetchedAtWibLabel}"
                            )
                        )
                    }
                }
            }
        }
    }

    fun selectManualBmkgCity(region: BmkgRegion) {
        _slice.update { it.copy(showCityPickerModal = false) }
        scope.launch {
            repository.saveBmkgCityPreference(region, useGps = false)
            loadWeatherSection(forceRefresh = true)
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _slice.update {
            it.copy(weather = it.weather.copy(hasLocationPermission = granted))
        }
        if (granted) {
            scope.launch {
                repository.setBmkgUseGps(true)
                loadWeatherSection(forceRefresh = true)
            }
        } else {
            _slice.update { it.copy(showCityPickerModal = true) }
        }
    }

    fun setShowCityPickerModal(show: Boolean) {
        _slice.update { it.copy(showCityPickerModal = show) }
    }

    fun retrySection(sectionKey: String) {
        if (!isOnline()) return
        when (sectionKey) {
            "weather" -> loadWeatherSection(forceRefresh = true)
            "trending" -> loadTrendingSection()
            "covers_remixes" -> loadCoversRemixesSection()
            "indonesia_hits" -> loadIndonesiaHitsSection()
            "new_releases" -> loadNewReleasesSection()
            "music_videos" -> loadMusicVideosSection()
            "live_performances" -> loadLivePerformancesSection()
        }
    }

    fun openMixDetail(mix: SongMix) {
        detailJob?.cancel()
        _slice.update {
            it.copy(
                discoveryDetailModal = DiscoveryDetailModalState(
                    kind = DiscoveryDetailKind.MIX,
                    id = mix.id,
                    title = mix.title,
                    subtitle = mix.subtitle,
                    badge = mix.badge,
                    coverUrl = mix.coverUrl,
                    songs = mix.songs,
                    isLoading = false,
                    canLoadMore = false,
                    targetCount = mix.songs.size
                )
            )
        }
    }

    fun openMoodDetail(mood: MoodCategory) {
        detailJob?.cancel()
        val cacheKey = "mood_${mood.id}"
        val cached = categoryCache[cacheKey]?.takeIf {
            System.currentTimeMillis() - it.cachedAtMs < CATEGORY_CACHE_TTL_MS
        }
        if (cached != null) {
            _slice.update {
                it.copy(
                    discoveryDetailModal = DiscoveryDetailModalState(
                        kind = DiscoveryDetailKind.MOOD,
                        id = mood.id,
                        title = mood.name,
                        subtitle = mood.description,
                        badge = mood.emblemTag,
                        coverUrl = cached.songs.firstOrNull { s -> !s.coverUrl.isNullOrBlank() }?.coverUrl,
                        songs = cached.songs,
                        isLoading = false,
                        canLoadMore = cached.hasMoreQueries,
                        nextPageIndex = cached.nextQueryIndex,
                        targetCount = 20,
                        selectedMood = mood
                    )
                )
            }
            return
        }

        _slice.update {
            it.copy(
                discoveryDetailModal = DiscoveryDetailModalState(
                    kind = DiscoveryDetailKind.MOOD,
                    id = mood.id,
                    title = mood.name,
                    subtitle = mood.description,
                    badge = mood.emblemTag,
                    isLoading = true,
                    targetCount = 20,
                    selectedMood = mood
                )
            )
        }

        detailJob = scope.launch {
            val res = repository.fetchCategorySongsPage(
                categoryName = mood.name,
                queries = mood.queries,
                existingSongIds = emptySet(),
                startQueryIndex = 0,
                targetNewCount = 20,
                maxQueriesPerCall = mood.queries.size
            )
            if (res.songs.isNotEmpty()) {
                categoryCache[cacheKey] = CachedCategorySongs(
                    songs = res.songs,
                    nextQueryIndex = res.nextQueryIndex,
                    hasMoreQueries = res.hasMoreQueries,
                    cachedAtMs = System.currentTimeMillis()
                )
            }
            _slice.update { cur ->
                val active = cur.discoveryDetailModal ?: return@update cur
                if (active.id != mood.id || active.kind != DiscoveryDetailKind.MOOD) return@update cur
                cur.copy(
                    discoveryDetailModal = active.copy(
                        songs = res.songs,
                        coverUrl = res.songs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                        isLoading = false,
                        canLoadMore = res.hasMoreQueries,
                        nextPageIndex = res.nextQueryIndex,
                        errorMessage = if (res.songs.isEmpty()) res.errorMessage ?: "Belum ada lagu untuk suasana ${mood.name}." else null
                    )
                )
            }
        }
    }

    fun openGenreDetail(genre: GenreCategory) {
        detailJob?.cancel()
        val cacheKey = "genre_${genre.id}"
        val cached = categoryCache[cacheKey]?.takeIf {
            System.currentTimeMillis() - it.cachedAtMs < CATEGORY_CACHE_TTL_MS
        }
        if (cached != null) {
            _slice.update {
                it.copy(
                    discoveryDetailModal = DiscoveryDetailModalState(
                        kind = DiscoveryDetailKind.GENRE,
                        id = genre.id,
                        title = genre.name,
                        subtitle = genre.description,
                        badge = genre.emblemTag,
                        coverUrl = cached.songs.firstOrNull { s -> !s.coverUrl.isNullOrBlank() }?.coverUrl,
                        songs = cached.songs,
                        isLoading = false,
                        canLoadMore = cached.hasMoreQueries,
                        nextPageIndex = cached.nextQueryIndex,
                        targetCount = 30,
                        selectedGenre = genre
                    )
                )
            }
            return
        }

        _slice.update {
            it.copy(
                discoveryDetailModal = DiscoveryDetailModalState(
                    kind = DiscoveryDetailKind.GENRE,
                    id = genre.id,
                    title = genre.name,
                    subtitle = genre.description,
                    badge = genre.emblemTag,
                    isLoading = true,
                    targetCount = 30,
                    selectedGenre = genre
                )
            )
        }

        detailJob = scope.launch {
            val res = repository.fetchCategorySongsPage(
                categoryName = genre.name,
                queries = genre.queries,
                existingSongIds = emptySet(),
                startQueryIndex = 0,
                targetNewCount = 30,
                maxQueriesPerCall = genre.queries.size
            )
            if (res.songs.isNotEmpty()) {
                categoryCache[cacheKey] = CachedCategorySongs(
                    songs = res.songs,
                    nextQueryIndex = res.nextQueryIndex,
                    hasMoreQueries = res.hasMoreQueries,
                    cachedAtMs = System.currentTimeMillis()
                )
            }
            _slice.update { cur ->
                val active = cur.discoveryDetailModal ?: return@update cur
                if (active.id != genre.id || active.kind != DiscoveryDetailKind.GENRE) return@update cur
                cur.copy(
                    discoveryDetailModal = active.copy(
                        songs = res.songs,
                        coverUrl = res.songs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                        isLoading = false,
                        canLoadMore = res.hasMoreQueries,
                        nextPageIndex = res.nextQueryIndex,
                        errorMessage = if (res.songs.isEmpty()) res.errorMessage ?: "Belum ada lagu tersedia untuk genre ${genre.name}." else null
                    )
                )
            }
        }
    }

    fun loadMoreCategorySongs() {
        val active = _slice.value.discoveryDetailModal ?: return
        if (active.isLoading || active.isLoadingMore || !active.canLoadMore) return
        val queries = when (active.kind) {
            DiscoveryDetailKind.GENRE -> active.selectedGenre?.queries.orEmpty()
            DiscoveryDetailKind.MOOD -> active.selectedMood?.queries.orEmpty()
            DiscoveryDetailKind.MIX -> emptyList()
        }
        if (queries.isEmpty() || active.nextPageIndex >= queries.size) return

        detailJob = scope.launch {
            _slice.update { cur ->
                cur.copy(discoveryDetailModal = cur.discoveryDetailModal?.copy(isLoadingMore = true))
            }
            val res = repository.fetchCategorySongsPage(
                categoryName = active.title,
                queries = queries,
                existingSongIds = active.songs.map { it.id }.toSet(),
                startQueryIndex = active.nextPageIndex,
                targetNewCount = 20,
                maxQueriesPerCall = 2
            )
            _slice.update { cur ->
                val modal = cur.discoveryDetailModal ?: return@update cur
                if (modal.id != active.id) return@update cur
                val merged = (modal.songs + res.songs).distinctBy { it.id }
                val cacheKey = if (modal.kind == DiscoveryDetailKind.GENRE) "genre_${modal.id}" else "mood_${modal.id}"
                categoryCache[cacheKey] = CachedCategorySongs(
                    songs = merged,
                    nextQueryIndex = res.nextQueryIndex,
                    hasMoreQueries = res.hasMoreQueries,
                    cachedAtMs = System.currentTimeMillis()
                )
                cur.copy(
                    discoveryDetailModal = modal.copy(
                        songs = merged,
                        isLoadingMore = false,
                        canLoadMore = res.hasMoreQueries,
                        nextPageIndex = res.nextQueryIndex
                    )
                )
            }
        }
    }

    fun retryDiscoveryDetail() {
        val active = _slice.value.discoveryDetailModal ?: return
        when (active.kind) {
            DiscoveryDetailKind.GENRE -> {
                categoryCache.remove("genre_${active.id}")
                active.selectedGenre?.let { openGenreDetail(it) }
            }
            DiscoveryDetailKind.MOOD -> {
                categoryCache.remove("mood_${active.id}")
                active.selectedMood?.let { openMoodDetail(it) }
            }
            DiscoveryDetailKind.MIX -> Unit
        }
    }

    fun closeDiscoveryDetail() {
        detailJob?.cancel()
        _slice.update { it.copy(discoveryDetailModal = null) }
    }

    private fun loadTrendingSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(trending = it.sections.trending.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("Trending Music 2026", "Top Global Hits 2026"),
                defaultGenre = "Trending",
                markPopular = true
            )
            res.onSuccess { list ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            trending = HomeSectionState(
                                items = list.distinctBy { s -> s.id }.take(15),
                                isLoading = false,
                                emptyMessage = if (list.isEmpty()) "Belum ada lagu trending ditemukan." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            trending = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat lagu trending."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun loadCoversRemixesSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(coversRemixes = it.sections.coversRemixes.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("Lagu Cover Akustik Indonesia", "Official Remix Songs 2026"),
                defaultGenre = "Cover & Remix"
            )
            res.onSuccess { list ->
                val verified = list
                    .distinctBy { it.id }
                    .filter { HomeDiscoveryEngine.isCoverOrRemixTrack(it) }
                    .map { CoverRemixTrack(song = it, tag = HomeDiscoveryEngine.tagCoverOrRemix(it)) }
                    .take(15)
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            coversRemixes = HomeSectionState(
                                items = verified,
                                isLoading = false,
                                emptyMessage = if (verified.isEmpty()) "Belum ada versi cover atau remix terverifikasi." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            coversRemixes = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat Covers & Remixes."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun loadIndonesiaHitsSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(indonesiaHits = it.sections.indonesiaHits.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("Top Hits Indonesia 2026", "Lagu Pop Indonesia Terpopuler"),
                defaultGenre = "Indonesia Hits",
                markPopular = true
            )
            res.onSuccess { list ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            indonesiaHits = HomeSectionState(
                                items = list.distinctBy { s -> s.id }.take(15),
                                isLoading = false,
                                emptyMessage = if (list.isEmpty()) "Belum ada data Indonesia Hits." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            indonesiaHits = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat Indonesia Hits."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun loadNewReleasesSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(newReleases = it.sections.newReleases.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("New Music Releases 2026", "Lagu Indonesia Terbaru 2026"),
                defaultGenre = "Rilis Baru",
                markNewRelease = true
            )
            res.onSuccess { list ->
                val sorted = HomeDiscoveryEngine.sortNewReleases(list).take(15)
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            newReleases = HomeSectionState(
                                items = sorted,
                                isLoading = false,
                                emptyMessage = if (sorted.isEmpty()) "Belum ada rilis terbaru tersedia." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            newReleases = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat rilis terbaru."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun loadMusicVideosSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(musicVideos = it.sections.musicVideos.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("Official Music Video Hits 2026", "Video Klip Pop Indonesia"),
                defaultGenre = "Music Video"
            )
            res.onSuccess { list ->
                val videos = HomeDiscoveryEngine.toMusicVideoItems(list).take(12)
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            musicVideos = HomeSectionState(
                                items = videos,
                                isLoading = false,
                                emptyMessage = if (videos.isEmpty()) "Belum ada music video tersedia." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            musicVideos = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat Music Video."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun loadLivePerformancesSection() {
        scope.launch {
            _slice.update { it.copy(sections = it.sections.copy(livePerformances = it.sections.livePerformances.copy(isLoading = true, errorMessage = null))) }
            val res = repository.fetchDiscoverySongs(
                queries = listOf("Live Performance Concert Session", "Live Acoustic Session Indonesia"),
                defaultGenre = "Live Session"
            )
            res.onSuccess { list ->
                val liveItems = HomeDiscoveryEngine.toLivePerformanceItems(list).take(12)
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            livePerformances = HomeSectionState(
                                items = liveItems,
                                isLoading = false,
                                emptyMessage = if (liveItems.isEmpty()) "Belum ada penampilan live terverifikasi." else null
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _slice.update {
                    it.copy(
                        sections = it.sections.copy(
                            livePerformances = HomeSectionState(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal memuat Live Performances."
                            )
                        )
                    )
                }
            }
        }
    }

    private fun markSectionsOfflineFallback() {
        _slice.update {
            it.copy(
                sections = Phase6DiscoverySectionsState(
                    trending = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat."),
                    coversRemixes = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat."),
                    indonesiaHits = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat."),
                    newReleases = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat."),
                    musicVideos = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat."),
                    livePerformances = HomeSectionState(isLoading = false, errorMessage = "Offline • Sambungkan internet untuk memuat.")
                )
            )
        }
    }

    fun hasCoarseLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private suspend fun resolveRegionFromDeviceLocation(): BmkgRegion? = withContext(Dispatchers.IO) {
        if (!hasCoarseLocationPermission()) return@withContext null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
        val location: Location? = runCatching {
            val providers = lm.getProviders(true)
            providers
                .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
                .maxByOrNull { it.time }
        }.getOrNull()

        if (location == null) return@withContext null

        val cityHint = runCatching {
            val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
            val addr = addresses?.firstOrNull()
            listOfNotNull(addr?.subAdminArea, addr?.locality, addr?.adminArea).joinToString(" ")
        }.getOrNull()

        BmkgWeatherService.findNearestRegion(
            lat = location.latitude,
            lon = location.longitude,
            cityHint = cityHint
        )
    }

    fun release() {
        weatherJob?.cancel()
        periodicWeatherJob?.cancel()
        detailJob?.cancel()
    }

    companion object {
        private const val CATEGORY_CACHE_TTL_MS = 15 * 60 * 1000L
        const val WEATHER_PERIODIC_REFRESH_MS = 15 * 60 * 1000L
        const val WEATHER_UNAVAILABLE_MESSAGE = "Informasi cuaca sementara tidak tersedia."
    }
}
