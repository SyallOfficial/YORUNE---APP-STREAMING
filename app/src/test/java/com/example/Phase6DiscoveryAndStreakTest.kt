package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.domain.GreetingCalculator
import com.example.data.domain.HomeDiscoveryEngine
import com.example.data.domain.StreakCalculator
import com.example.data.local.UserPreferencesRepository.StoredStreakSnapshot
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.DiscoveryDetailKind
import com.example.data.model.DiscoveryDetailModalState
import com.example.data.model.GenreCategory
import com.example.data.model.GreetingInfo
import com.example.data.model.HomeSectionState
import com.example.data.model.ListeningHistoryEntry
import com.example.data.model.ListeningStreakState
import com.example.data.model.MusicSourceType
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.StreakDayStatus
import com.example.data.model.UserSession
import com.example.data.model.WeatherForecastInfo
import com.example.data.model.WeatherMoodBucket
import com.example.data.model.WeatherSectionState
import com.example.data.remote.BmkgWeatherService
import com.example.data.remote.SoreviaMusicApiService
import com.example.data.remote.SupabaseDatabaseService
import com.example.ui.components.BmkgCityPickerModal
import com.example.ui.components.DiscoveryDetailModal
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SoreviaTheme
import com.example.ui.viewmodel.CoverRemixTrack
import com.example.ui.viewmodel.SoreviaUiState
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase6DiscoveryAndStreakTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun timeAt(hour: Int, minute: Int = 15): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
            set(2026, Calendar.DECEMBER, 2, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleSong(
        id: String,
        title: String,
        artist: String = "Sorevia Artist",
        album: String = "Monokrom",
        genre: String = "Pop Indonesia",
        releaseYear: Int = 2026,
        isPopular: Boolean = false,
        isNewRelease: Boolean = false,
        videoId: String? = id
    ): Song = Song(
        id = id,
        title = title,
        artistName = artist,
        albumTitle = album,
        genre = genre,
        durationMs = 210_000L,
        audioUrl = "https://music.youtube.com/watch?v=${videoId ?: id}",
        videoId = videoId,
        watchUrl = videoId?.let { "https://youtube.com/watch?v=$it" },
        sourceType = MusicSourceType.STREAMING,
        releaseYear = releaseYear,
        isPopular = isPopular,
        isNewRelease = isNewRelease
    )

    @Test
    fun greetingCalculator_mapsAllTimePeriods_andHandlesNamedOrAnonymousUsers() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")

        val morning = GreetingCalculator.computeGreeting("Raka", timeAt(7, 30), tz)
        assertEquals("Selamat pagi", morning.timePeriodGreeting)
        assertEquals("Selamat pagi, Raka", morning.displayGreeting)
        assertTrue(morning.dateLabel.contains("2026"))

        val noonAnon = GreetingCalculator.computeGreeting("Pendengar Sorevia", timeAt(12, 0), tz)
        assertEquals("Selamat siang", noonAnon.timePeriodGreeting)
        assertEquals("Selamat siang", noonAnon.displayGreeting)

        val afternoonBlank = GreetingCalculator.computeGreeting("   ", timeAt(16, 45), tz)
        assertEquals("Selamat sore", afternoonBlank.timePeriodGreeting)
        assertEquals("Selamat sore", afternoonBlank.displayGreeting)

        val night = GreetingCalculator.computeGreeting("Nadia", timeAt(21, 10), tz)
        assertEquals("Selamat malam", night.timePeriodGreeting)
        assertEquals("Selamat malam, Nadia", night.displayGreeting)
    }

    @Test
    fun streakCalculator_enforcesFirstDay_sameDay_consecutiveDay_andResetRules() {
        val owner = "user_123"
        val empty = StoredStreakSnapshot(ownerKey = owner)

        // 1. First login -> streak = 1
        val day1 = StreakCalculator.recordDailyLogin(empty, owner, "2026-12-01")
        assertEquals(1, day1.currentStreak)
        assertEquals(1, day1.longestStreak)
        assertFalse(day1.streakWasReset)

        val snap1 = StoredStreakSnapshot(
            ownerKey = owner,
            currentStreak = day1.currentStreak,
            longestStreak = day1.longestStreak,
            lastLoginDate = day1.lastLoginDate,
            activityDates = day1.activityDates
        )

        // 2. Same day repeat -> unchanged (no double count)
        val sameDay = StreakCalculator.recordDailyLogin(snap1, owner, "2026-12-01")
        assertEquals(1, sameDay.currentStreak)
        assertEquals(1, sameDay.longestStreak)

        // 3. Consecutive day -> +1
        val day2 = StreakCalculator.recordDailyLogin(snap1, owner, "2026-12-02")
        assertEquals(2, day2.currentStreak)
        assertEquals(2, day2.longestStreak)

        val snap2 = StoredStreakSnapshot(
            ownerKey = owner,
            currentStreak = day2.currentStreak,
            longestStreak = day2.longestStreak,
            lastLoginDate = day2.lastLoginDate,
            activityDates = day2.activityDates
        )

        val day3 = StreakCalculator.recordDailyLogin(snap2, owner, "2026-12-03")
        assertEquals(3, day3.currentStreak)
        assertEquals(3, day3.longestStreak)

        val snap3 = StoredStreakSnapshot(
            ownerKey = owner,
            currentStreak = day3.currentStreak,
            longestStreak = day3.longestStreak,
            lastLoginDate = day3.lastLoginDate,
            activityDates = day3.activityDates
        )

        // Display check on Dec 4 (yesterday logged in -> still valid streak pending today login)
        val pendingToday = StreakCalculator.evaluateDisplayStatus(3, 3, "2026-12-03", "2026-12-04")
        assertEquals(3, pendingToday.effectiveCurrentStreak)
        assertFalse(pendingToday.streakBrokenBeforeLogin)
        assertFalse(pendingToday.loggedInToday)

        // Display check on Dec 5 (skipped full day Dec 4 -> resets display streak to 0, keeps longest)
        val brokenDisplay = StreakCalculator.evaluateDisplayStatus(3, 3, "2026-12-03", "2026-12-05")
        assertEquals(0, brokenDisplay.effectiveCurrentStreak)
        assertEquals(3, brokenDisplay.longestStreak)
        assertTrue(brokenDisplay.streakBrokenBeforeLogin)

        // 4. Login after missed full day -> restarts at 1 while preserving longestStreak == 3
        val restarted = StreakCalculator.recordDailyLogin(snap3, owner, "2026-12-05")
        assertEquals(1, restarted.currentStreak)
        assertEquals(3, restarted.longestStreak)
        assertTrue(restarted.streakWasReset)

        // 5. 7-day calendar window
        val week = StreakCalculator.buildLastSevenDays(restarted.activityDates, "2026-12-05")
        assertEquals(7, week.size)
        assertEquals("2026-12-05", week.last().isoDate)
        assertTrue(week.last().isToday)
        assertTrue(week.last().isActive)
        assertFalse(week.first().isActive)
    }

    @Test
    fun supabaseStreakRpcParser_parsesPostgrestArrayPayload() {
        val raw = """
            [
              {
                "current_streak": 4,
                "longest_streak": 9,
                "last_login_date": "2026-12-02",
                "recent_activity_dates": ["2026-11-30", "2026-12-01", "2026-12-02"],
                "logged_in_today": true,
                "streak_reset": false
              }
            ]
        """.trimIndent()

        val parsed = SupabaseDatabaseService.parseStreakRpcResponse(raw)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.currentStreak)
        assertEquals(9, parsed.longestStreak)
        assertEquals("2026-12-02", parsed.lastLoginDate)
        assertTrue(parsed.recentActivityDates.contains("2026-12-01"))
        assertTrue(parsed.loggedInToday)
        assertFalse(parsed.streakReset)
        assertNull(SupabaseDatabaseService.parseStreakRpcResponse("[]"))
    }

    @Test
    fun bmkgWeatherParser_parsesNestedCuacaPayload_andMapsMoodBuckets() {
        val bandung = BmkgWeatherService.findByAdm4("32.73.03.1004")
        val noonMs = timeAt(13, 0)
        val sampleBmkgJson = """
            {
              "lokasi": {
                "adm4": "32.73.03.1004",
                "provinsi": "Jawa Barat",
                "kotkab": "Kota Bandung",
                "kecamatan": "Sumur Bandung"
              },
              "data": [
                {
                  "lokasi": {
                    "provinsi": "Jawa Barat",
                    "kotkab": "Kota Bandung",
                    "kecamatan": "Sumur Bandung"
                  },
                  "cuaca": [
                    [
                      {
                        "utc_datetime": "2026-12-02 06:00:00",
                        "local_datetime": "2026-12-02 13:00:00",
                        "t": 23,
                        "hu": 88,
                        "weather_desc": "Hujan Ringan",
                        "weather_desc_en": "Light Rain",
                        "image": "https://api-apps.bmkg.go.id/storage/icon/cuaca/hujan-ringan-am.svg"
                      }
                    ]
                  ]
                }
              ]
            }
        """.trimIndent()

        val info = BmkgWeatherService.parseBmkgWeatherJson(
            rawJson = sampleBmkgJson,
            fallbackRegion = bandung,
            usedDeviceLocation = true,
            nowMs = noonMs
        )

        assertEquals("Kota Bandung", info.region.cityName)
        assertEquals("Sumur Bandung", info.region.districtLabel)
        assertEquals(23, info.temperatureCelsius)
        assertEquals(88, info.humidityPercent)
        assertEquals("Hujan Ringan", info.conditionDesc)
        assertEquals(WeatherMoodBucket.RAINY, info.moodBucket)
        assertTrue(info.atmosphericPrompt.contains("Kota Bandung"))
        assertTrue(info.usedDeviceLocation)

        val jakartaTz = TimeZone.getTimeZone("Asia/Jakarta")
        assertEquals(
            WeatherMoodBucket.CLEAR_BRIGHT,
            BmkgWeatherService.mapWeatherToMoodBucket("Cerah", 31, timeAt(12, 0), jakartaTz)
        )
        assertEquals(
            WeatherMoodBucket.CLOUDY_COOL,
            BmkgWeatherService.mapWeatherToMoodBucket("Berawan", 26, timeAt(14, 0), jakartaTz)
        )
        assertEquals(
            WeatherMoodBucket.NIGHT_CHILL,
            BmkgWeatherService.mapWeatherToMoodBucket("Cerah", 25, timeAt(21, 30), jakartaTz)
        )

        val nearest = BmkgWeatherService.findNearestRegion(-6.91, 107.61, cityHint = null)
        assertEquals("32.73.03.1004", nearest.adm4)

        var threw = false
        try {
            BmkgWeatherService.parseBmkgWeatherJson("""{"data":[]}""", bandung, false)
        } catch (_: IOException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun homeDiscoveryEngine_personalizesAndFiltersStrictlyWithoutFabrication() {
        assertEquals(15, HomeDiscoveryEngine.MOODS.size)
        assertEquals(25, HomeDiscoveryEngine.GENRES.size)
        assertTrue(HomeDiscoveryEngine.GENRES.all { it.queries.size >= 4 })

        val a1 = Artist(id = "a1", name = "Tulus", genre = "Pop Indonesia")
        val a2 = Artist(id = "a2", name = "Hindia", genre = "Indie Pop")
        val a3 = Artist(id = "a3", name = "NIKI", genre = "R&B")

        val s1 = sampleSong("v1", "Hati-Hati di Jalan", artist = "Tulus", genre = "Pop Indonesia", isPopular = true)
        val s2 = sampleSong("v2", "Evaluasi (Live Session)", artist = "Hindia", genre = "Indie Pop")
        val s3 = sampleSong("v3", "Lowkey (Lofi Remix)", artist = "NIKI", genre = "R&B")
        val s4 = sampleSong("v4", "Monokrom (Acoustic Cover)", artist = "Tulus", genre = "Pop Indonesia", releaseYear = 2025)
        val allSongs = listOf(s1, s2, s3, s4)

        // Personalization priority
        val rankedArtists = HomeDiscoveryEngine.curateArtistsForYou(
            allArtists = listOf(a1, a2, a3),
            allSongs = allSongs,
            favoriteSongs = listOf(s2),
            history = listOf(ListeningHistoryEntry("v2", 1_000L, 0L)),
            searchHistory = listOf("Hindia")
        )
        assertEquals("Hindia", rankedArtists.first().name)

        // Andalanmu without history falls back to popular recommendation honestly
        val andalanCold = HomeDiscoveryEngine.curateAndalanmu(allSongs, emptyList(), emptyList(), emptyList())
        assertFalse(andalanCold.isPersonalized)
        assertTrue(andalanCold.subtitle.contains("populer", ignoreCase = true))

        val andalanWarm = HomeDiscoveryEngine.curateAndalanmu(
            allSongs,
            favoriteSongs = listOf(s2),
            history = listOf(ListeningHistoryEntry("v2", 1_000L, 0L)),
            searchHistory = listOf("Hindia")
        )
        assertTrue(andalanWarm.isPersonalized)
        assertEquals("v2", andalanWarm.songs.first().id)

        // Cover/Remix verification
        assertFalse(HomeDiscoveryEngine.isCoverOrRemixTrack(s1))
        assertTrue(HomeDiscoveryEngine.isCoverOrRemixTrack(s3))
        assertEquals("Remix", HomeDiscoveryEngine.tagCoverOrRemix(s3))
        assertTrue(HomeDiscoveryEngine.isCoverOrRemixTrack(s4))
        assertEquals("Cover", HomeDiscoveryEngine.tagCoverOrRemix(s4))

        // Live performance strict verification
        val liveItems = HomeDiscoveryEngine.toLivePerformanceItems(allSongs)
        assertEquals(1, liveItems.size)
        assertEquals("v2", liveItems.first().id)
        assertEquals("Studio Session", liveItems.first().performanceTag)

        // Music Video extraction
        val mvs = HomeDiscoveryEngine.toMusicVideoItems(listOf(s1, s2.copy(videoId = null, watchUrl = null, audioUrl = "content://local/1")))
        assertEquals(1, mvs.size)
        assertEquals("https://youtube.com/watch?v=v1", mvs.first().watchUrl)

        // Mix generation
        val mixes = HomeDiscoveryEngine.buildSongMixes(
            allSongs = allSongs,
            favoriteSongs = listOf(s1, s4),
            recentSongs = listOf(s2),
            editorialPlaylists = listOf(
                Playlist(id = "pl1", name = "Editorial Monokrom", songIds = listOf("v1", "v2"), isEditorial = true)
            )
        )
        assertTrue(mixes.any { it.id == "mix_personal" })
        assertTrue(mixes.any { it.id == "mix_pl_pl1" })
    }

    @Test
    fun musicApiService_multiQueryCategoryPagination_deduplicatesWithoutPadding() = runBlocking {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val q = chain.request().url.queryParameter("query").orEmpty()
                val songsJson = when {
                    q.contains("Pop Hits") -> """
                        [
                          {"videoId":"id_1","title":"Lagu Satu","artists":[{"name":"Artis A"}],"duration":"3:10"},
                          {"videoId":"id_2","title":"Lagu Dua","artists":[{"name":"Artis B"}],"duration":"3:20"}
                        ]
                    """
                    q.contains("Best Pop") -> """
                        [
                          {"videoId":"id_2","title":"Lagu Dua","artists":[{"name":"Artis B"}],"duration":"3:20"},
                          {"videoId":"id_3","title":"Lagu Tiga","artists":[{"name":"Artis C"}],"duration":"3:40"}
                        ]
                    """
                    else -> "[]"
                }
                val body = """{"result":{"songs":$songsJson}}""".trimIndent()
                    .toResponseBody("application/json".toMediaType())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body)
                    .build()
            }
            .build()

        val api = SoreviaMusicApiService(
            baseUrlProvider = { "https://malz-official.com/music/api.php?endpoint=" },
            client = fakeClient
        )

        val page1 = api.fetchCategorySongsPage(
            categoryName = "Pop",
            queries = listOf("Pop Hits", "Best Pop", "Extra Pop"),
            startQueryIndex = 0,
            targetNewCount = 30,
            maxQueriesPerCall = 2
        )

        // id_2 appeared in both queries -> deduplicated to 3 genuine items, never padded to 30
        assertEquals(3, page1.songs.size)
        assertEquals(listOf("id_1", "id_2", "id_3"), page1.songs.map { it.id })
        assertTrue(page1.hasMoreQueries)
        assertEquals(2, page1.nextQueryIndex)
    }

    @Test
    fun homeScreen_rendersGreetingWeatherStreak_withoutAutoPlay_andScrollsToGenres() {
        var autoPlayed = false
        var openedGenre: GenreCategory? = null

        val bandung = BmkgWeatherService.findByAdm4("32.73.03.1004")
        val demoSongs = (1..24).map { idx ->
            sampleSong(
                id = "pop_$idx",
                title = "Lagu Pop $idx",
                artist = "Musisi $idx",
                genre = "Pop Indonesia",
                isPopular = true,
                isNewRelease = idx <= 4
            )
        }
        val favSong = demoSongs.first().copy(isFavorite = true)

        val uiState = SoreviaUiState(
            isBootstrapping = false,
            isRefreshingCatalog = false,
            session = UserSession(userId = "u1", fullName = "Nadia", isLocalMode = true),
            greetingInfo = GreetingInfo(
                timePeriodGreeting = "Selamat sore",
                displayGreeting = "Selamat sore, Nadia",
                dateLabel = "Rabu, 2 Desember 2026"
            ),
            weatherSection = WeatherSectionState(
                forecast = WeatherForecastInfo(
                    region = bandung,
                    conditionDesc = "Hujan Ringan",
                    temperatureCelsius = 24,
                    humidityPercent = 85,
                    updatedAtLabel = "Update 15:00",
                    atmosphericPrompt = "Bandung sedang hujan ringan. Temani suasananya dengan musik akustik pilihan.",
                    moodBucket = WeatherMoodBucket.RAINY,
                    usedDeviceLocation = false
                ),
                songs = demoSongs.take(3),
                selectedRegion = bandung
            ),
            streakState = ListeningStreakState(
                currentStreak = 2,
                longestStreak = 7,
                lastLoginDate = "2026-12-02",
                loggedInToday = true,
                recentSevenDays = listOf(
                    StreakDayStatus("2026-12-01", "Sel", "1", isActive = true, isToday = false),
                    StreakDayStatus("2026-12-02", "Rab", "2", isActive = true, isToday = true)
                ),
                statusBadge = "Aktif hari ini"
            ),
            artistsForYou = listOf(Artist(id = "art1", name = "Tulus", genre = "Pop Indonesia")),
            albums = listOf(Album(id = "alb1", title = "Manusia", artistId = "art1", artistName = "Tulus")),
            andalanmuTitle = "Andalanmu",
            andalanmuSubtitle = "Rekomendasi populer untuk memulai aktivitas mendengarkan",
            andalanmuSongs = demoSongs.take(4),
            listenersSubtitle = "Pilihan kurasi lagu dan artis untuk menemani harimu",
            listenersSongs = demoSongs.take(4),
            favoriteSongs = listOf(favSong),
            trendingSection = HomeSectionState(items = demoSongs.take(4)),
            coversRemixesSection = HomeSectionState(
                items = listOf(CoverRemixTrack(demoSongs[1].copy(title = "Senja (Cover)"), "Cover"))
            ),
            indonesiaHitsSection = HomeSectionState(items = demoSongs.take(4)),
            newReleasesSection = HomeSectionState(items = demoSongs.take(4)),
            allSongs = demoSongs
        )

        composeRule.setContent {
            SoreviaTheme {
                HomeScreen(
                    uiState = uiState,
                    onOpenExplore = {},
                    onPlaySong = { _, _ -> autoPlayed = true },
                    onOpenPlaylist = {},
                    onPlayPlaylist = {},
                    onCreatePlaylist = {},
                    onToggleSaveAlbum = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {},
                    onOpenGenreDetail = { openedGenre = it }
                )
            }
        }

        // Verify no auto-play happened on Home render
        assertFalse(autoPlayed)

        // Greeting, BMKG Weather & Attribution visible
        composeRule.onNodeWithText("Selamat sore, Nadia").assertIsDisplayed()
        composeRule.onNodeWithTag("bmkg_attribution_badge").assertIsDisplayed()

        // Scroll to Streak section (Section 3)
        composeRule.onNodeWithTag("home_screen_lazy_list")
            .performScrollToNode(hasTestTag("home_streak_card"))
        composeRule.onNodeWithText("2 Hari Streak").assertIsDisplayed()
        composeRule.onNodeWithText("Rekor 7 hari").assertIsDisplayed()

        // Scroll down to Suasana & Genre (Section 16)
        composeRule.onNodeWithTag("home_screen_lazy_list")
            .performScrollToNode(hasTestTag("home_genres_row"))
        composeRule.onNodeWithTag("home_moods_row").assertIsDisplayed()
        composeRule.onNodeWithTag("genre_card_pop").performClick()
        assertEquals("pop", openedGenre?.id)
    }

    @Test
    fun discoveryDetailModal_showsHonestSongCount_andTriggersPagination() {
        var loadedMore = false
        val demoSongs = (1..24).map { idx ->
            sampleSong(
                id = "pop_$idx",
                title = "Lagu Pop $idx",
                artist = "Musisi $idx",
                genre = "Pop"
            )
        }

        composeRule.setContent {
            SoreviaTheme {
                DiscoveryDetailModal(
                    state = DiscoveryDetailModalState(
                        kind = DiscoveryDetailKind.GENRE,
                        id = "pop",
                        title = "Pop",
                        subtitle = "Melodi populer global & terkini",
                        badge = "POP",
                        songs = demoSongs,
                        canLoadMore = true,
                        selectedGenre = HomeDiscoveryEngine.GENRES.first()
                    ),
                    currentSongId = null,
                    isPlaying = false,
                    highContrast = false,
                    compact = false,
                    onDismiss = {},
                    onRetry = {},
                    onLoadMore = { loadedMore = true },
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {},
                    onPlayNext = {}
                )
            }
        }

        composeRule.onNodeWithText("24 lagu tersedia").assertIsDisplayed()
        composeRule.onNodeWithTag("discovery_detail_list")
            .performScrollToNode(hasTestTag("discovery_load_more_btn"))
        composeRule.onNodeWithTag("discovery_load_more_btn").performClick()
        assertTrue(loadedMore)
    }

    @Test
    fun bmkgCityPickerModal_displaysOfficialAttribution_andSelectsCity() {
        var selectedCity: String? = null
        val bandung = BmkgWeatherService.findByAdm4("32.73.03.1004")

        composeRule.setContent {
            SoreviaTheme {
                BmkgCityPickerModal(
                    selectedAdm4 = bandung.adm4,
                    highContrast = false,
                    onSelectRegion = { selectedCity = it.cityName },
                    onUseDeviceLocation = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Pilih Wilayah Cuaca (BMKG)").assertIsDisplayed()
        composeRule.onNodeWithTag("bmkg_city_31.71.03.1001").performClick()
        assertEquals("Jakarta Pusat", selectedCity)
    }
}
