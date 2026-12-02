package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.domain.GreetingCalculator
import com.example.data.domain.SearchHistorySanitizer
import com.example.data.domain.StreakCalculator
import com.example.data.domain.WibTimeUtils
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.ExploreFilter
import com.example.data.model.GreetingInfo
import com.example.data.model.HomeSectionState
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import com.example.data.model.UserSession
import com.example.data.model.WeatherForecastInfo
import com.example.data.model.WeatherMoodBucket
import com.example.data.model.WeatherSectionState
import com.example.data.remote.BmkgWeatherService
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabaseDatabaseService
import com.example.ui.components.BmkgWeatherMusicCard
import com.example.ui.components.HomeGreetingSection
import com.example.ui.screens.ExploreScreen
import com.example.ui.theme.SoreviaTheme
import com.example.ui.viewmodel.SoreviaUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7ExploreWibBmkgTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun wibInstant(year: Int = 2026, month: Int = Calendar.DECEMBER, day: Int = 2, hour: Int, minute: Int): Long {
        return Calendar.getInstance(WibTimeUtils.ZONE_WIB).apply {
            clear()
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleSong(
        id: String,
        title: String,
        artist: String = "Tulus",
        album: String = "Manusia"
    ): Song = Song(
        id = id,
        title = title,
        artistName = artist,
        albumTitle = album,
        genre = "Pop Indonesia",
        durationMs = 215_000L,
        audioUrl = "https://music.youtube.com/watch?v=$id",
        videoId = id,
        sourceType = MusicSourceType.STREAMING,
        isPopular = true
    )

    // =========================================================================
    // WIB REALTIME TESTS (1 - 4)
    // =========================================================================

    @Test
    fun wibGreetingCalculator_enforcesExactWibBoundaries_independentOfDeviceTimezone() {
        val previousDefault = TimeZone.getDefault()
        try {
            // Simulate device set to US/Eastern (New York, UTC-5 -> 12 hours behind WIB)
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))

            // 04:59 WIB -> Malam
            assertEquals(
                "Selamat malam, Raka",
                GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 4, minute = 59)).displayGreeting
            )
            // 05:00 WIB -> Pagi
            assertEquals(
                "Selamat pagi, Raka",
                GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 5, minute = 0)).displayGreeting
            )
            // 10:59 WIB -> Pagi
            assertEquals(
                "Selamat pagi",
                GreetingCalculator.computeGreeting("Pendengar Sorevia", wibInstant(hour = 10, minute = 59)).displayGreeting
            )
            // 11:00 WIB -> Siang
            assertEquals(
                "Selamat siang, Raka",
                GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 11, minute = 0)).displayGreeting
            )
            // 14:59 WIB -> Siang
            assertEquals(
                "Selamat siang",
                GreetingCalculator.computeGreeting("", wibInstant(hour = 14, minute = 59)).displayGreeting
            )
            // 15:00 WIB -> Sore
            assertEquals(
                "Selamat sore, Raka",
                GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 15, minute = 0)).displayGreeting
            )
            // 17:59 WIB -> Sore
            assertEquals(
                "Selamat sore",
                GreetingCalculator.computeGreeting(null, wibInstant(hour = 17, minute = 59)).displayGreeting
            )
            // 18:00 WIB -> Malam
            assertEquals(
                "Selamat malam, Raka",
                GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 18, minute = 0)).displayGreeting
            )

            // Calendar rollover test: 2026-12-03 01:15 WIB is still Dec 2 in New York, must report Dec 3 WIB
            val wibEarlyMorningDec3 = wibInstant(day = 3, hour = 1, minute = 15)
            assertEquals("2026-12-03", StreakCalculator.todayIso(wibEarlyMorningDec3))
            val dec3Greeting = GreetingCalculator.computeGreeting("Nadia", wibEarlyMorningDec3)
            assertEquals("01:15 WIB", dec3Greeting.wibTimeLabel)
            assertTrue(dec3Greeting.dateLabel.contains("3 Desember 2026"))
        } finally {
            TimeZone.setDefault(previousDefault)
        }
    }

    @Test
    fun homeGreetingSection_updatesReactivelyAcrossWibBoundaryWithoutReload() {
        var greetingState by mutableStateOf(
            GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 10, minute = 59))
        )

        composeRule.setContent {
            SoreviaTheme {
                HomeGreetingSection(
                    greetingInfo = greetingState,
                    isRefreshing = false,
                    highContrast = false,
                    onRefreshClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Selamat pagi, Raka").assertIsDisplayed()
        composeRule.onNodeWithText("• 10:59 WIB").assertIsDisplayed()

        // Tick across 11:00 WIB boundary automatically
        composeRule.runOnUiThread {
            greetingState = GreetingCalculator.computeGreeting("Raka", wibInstant(hour = 11, minute = 0))
        }

        composeRule.onNodeWithText("Selamat siang, Raka").assertIsDisplayed()
        composeRule.onNodeWithText("• 11:00 WIB").assertIsDisplayed()
    }

    // =========================================================================
    // EXPLORE & SEARCH HISTORY TESTS (1 - 10)
    // =========================================================================

    @Test
    fun searchHistorySanitizer_blocksSensitiveSecrets_andDeduplicatesKeepingNewestOnTop() {
        // Sensitive strings must be rejected
        assertNull(SearchHistorySanitizer.sanitize("   "))
        assertNull(SearchHistorySanitizer.sanitize("a"))
        assertNull(SearchHistorySanitizer.sanitize("password=rahasia123"))
        assertNull(SearchHistorySanitizer.sanitize("Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"))
        assertNull(SearchHistorySanitizer.sanitize("eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.sig"))
        assertNull(SearchHistorySanitizer.sanitize("sk-test1234567890"))
        assertNull(SearchHistorySanitizer.sanitize("AIzaSyD-1234567890"))
        assertNull(SearchHistorySanitizer.sanitize("https://api.test.com/track?token=abc12345"))
        assertNull(SearchHistorySanitizer.sanitize("x".repeat(81)))

        // Valid music queries allowed and deduplicated case-insensitively
        assertEquals("Tulus Monokrom", SearchHistorySanitizer.sanitize("  Tulus   Monokrom  "))
        val merged = SearchHistorySanitizer.mergeOrderedHistory(
            primary = listOf("hindia", "NIKI"),
            secondary = listOf("Tulus", "Hindia", "password=123", "Payung Teduh")
        )
        assertEquals(listOf("hindia", "NIKI", "Tulus", "Payung Teduh"), merged)
    }

    @Test
    fun userPreferencesRepository_persistsOrderedHistory_withoutDuplicates_andSupportsRemoval() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesRepository(context)
        prefs.clearSearchHistory()

        prefs.addSearchHistory("Tulus")
        prefs.addSearchHistory("Hindia")
        prefs.addSearchHistory("password=secret123") // blocked
        prefs.addSearchHistory("tulus") // moves to top without duplicate

        val afterAdd = prefs.searchHistoryFlow.first()
        assertEquals(listOf("tulus", "Hindia"), afterAdd)

        prefs.removeSearchHistory("Hindia")
        assertEquals(listOf("tulus"), prefs.searchHistoryFlow.first())

        prefs.clearSearchHistory()
        assertTrue(prefs.searchHistoryFlow.first().isEmpty())
    }

    @Test
    fun exploreScreen_searchResultsFilterTabs_supportSongsArtistsAlbums_andTriggerClicks() {
        val song1 = sampleSong("s1", "Hati-Hati di Jalan", artist = "Tulus", album = "Manusia")
        val artist1 = Artist(id = "a1", name = "Tulus", genre = "Pop Indonesia")
        val album1 = Album(id = "alb1", title = "Manusia", artistId = "a1", artistName = "Tulus", releaseYear = 2022)

        var filterState by mutableStateOf(ExploreFilter.ALL)
        var playedSong: Song? = null
        var openedArtist: Artist? = null
        var openedAlbum: Album? = null

        composeRule.setContent {
            SoreviaTheme {
                ExploreScreen(
                    uiState = SoreviaUiState(
                        isBootstrapping = false,
                        searchQuery = "Tulus",
                        remoteSearchQuery = "Tulus",
                        remoteSearchSongs = listOf(song1),
                        remoteSearchArtists = listOf(artist1),
                        remoteSearchAlbums = listOf(album1),
                        exploreFilter = filterState
                    ),
                    onSearchQueryChange = {},
                    onSubmitSearch = {},
                    onRemoveHistoryItem = {},
                    onClearHistory = {},
                    onSelectFilter = { filterState = it },
                    onOpenArtist = { openedArtist = it },
                    onOpenAlbum = { openedAlbum = it },
                    onPlaySong = { s, _ -> playedSong = s },
                    onToggleSaveAlbum = {},
                    onToggleFollowArtist = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }

        // Verify filter tabs and ALL results rendered
        composeRule.onNodeWithTag("explore_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_filter_songs").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_filter_artists").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_filter_albums").assertIsDisplayed()

        // Test artist click
        composeRule.onNodeWithTag("artist_card_a1").performClick()
        assertEquals("Tulus", openedArtist?.name)

        // Filter to Albums -> click album
        composeRule.onNodeWithTag("explore_filter_albums").performClick()
        composeRule.onNodeWithTag("album_card_alb1").performClick()
        assertEquals("Manusia", openedAlbum?.title)

        // Filter to Songs -> click song
        composeRule.onNodeWithTag("explore_filter_songs").performClick()
        composeRule.onNodeWithTag("song_row_s1").performClick()
        assertEquals("s1", playedSong?.id)
    }

    @Test
    fun exploreScreen_historyInteractions_supportReSearch_singleDelete_andClearAllConfirmation() {
        var historyList by mutableStateOf(listOf("Hindia", "NIKI", "Tulus"))
        var submittedQuery: String? = null
        var clearConfirmedCount = 0

        composeRule.setContent {
            SoreviaTheme {
                ExploreScreen(
                    uiState = SoreviaUiState(
                        isBootstrapping = false,
                        searchQuery = "",
                        searchHistory = historyList,
                        trendingSearches = listOf("Pop Indonesia"),
                        trendingSection = HomeSectionState(items = listOf(sampleSong("s1", "Monokrom")))
                    ),
                    onSearchQueryChange = {},
                    onSubmitSearch = { submittedQuery = it },
                    onRemoveHistoryItem = { item -> historyList = historyList - item },
                    onClearHistory = {
                        clearConfirmedCount++
                        historyList = emptyList()
                    },
                    onSelectFilter = {},
                    onPlaySong = { _, _ -> },
                    onToggleSaveAlbum = {},
                    onToggleFollowArtist = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }

        composeRule.onNodeWithText("Riwayat Pencarian").assertIsDisplayed()

        // 1. Click item to re-search
        composeRule.onNodeWithTag("history_chip_Hindia").performClick()
        assertEquals("Hindia", submittedQuery)

        // 2. Delete single item
        composeRule.onNodeWithTag("remove_history_NIKI").performClick()
        assertEquals(listOf("Hindia", "Tulus"), historyList)

        // 3. Click Hapus Semua -> Cancel preserves history
        composeRule.onNodeWithTag("clear_all_history_btn").performClick()
        composeRule.onNodeWithTag("clear_history_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_clear_history_btn").performClick()
        assertEquals(0, clearConfirmedCount)
        assertEquals(2, historyList.size)

        // 4. Click Hapus Semua -> Confirm wipes history
        composeRule.onNodeWithTag("clear_all_history_btn").performClick()
        composeRule.onNodeWithTag("confirm_clear_history_btn").performClick()
        assertEquals(1, clearConfirmedCount)
        assertTrue(historyList.isEmpty())
    }

    @Test
    fun exploreScreen_searchInputAndDiscoverySections_renderLoadingClearAndModalsCleanly() {
        var currentQuery by mutableStateOf("")
        var openedGenreId: String? = null
        val songs = listOf(sampleSong("s_pop", "Sepatu", artist = "Tulus"))

        composeRule.setContent {
            SoreviaTheme {
                ExploreScreen(
                    uiState = SoreviaUiState(
                        isBootstrapping = false,
                        searchQuery = currentQuery,
                        isSearchingRemote = currentQuery.isNotEmpty(),
                        trendingSection = HomeSectionState(items = songs),
                        artists = listOf(Artist("art1", "Tulus", genre = "Pop Indonesia")),
                        albums = listOf(Album("alb1", "Gajah", "art1", "Tulus")),
                        allSongs = songs
                    ),
                    onSearchQueryChange = { currentQuery = it },
                    onSubmitSearch = {},
                    onRemoveHistoryItem = {},
                    onClearHistory = {},
                    onSelectFilter = {},
                    onOpenGenreDetail = { openedGenreId = it.id },
                    onPlaySong = { _, _ -> },
                    onToggleSaveAlbum = {},
                    onToggleFollowArtist = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }

        // Scroll to genre row in Discovery mode & tap a genre
        composeRule.onNodeWithTag("explore_screen_lazy_list")
            .performScrollToNode(hasTestTag("explore_genres_row"))
        composeRule.onNodeWithTag("genre_card_pop").performClick()
        assertEquals("pop", openedGenreId)

        // Scroll back to Search header, type query, verify loading spinner + clear button
        composeRule.onNodeWithTag("explore_screen_lazy_list")
            .performScrollToNode(hasTestTag("explore_search_input"))
        composeRule.onNodeWithTag("explore_search_input").performTextInput("Hindia")
        assertEquals("Hindia", currentQuery)
        composeRule.onNodeWithTag("explore_search_bar_loading").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_clear_search_btn").performClick()
        assertEquals("", currentQuery)
    }

    @Test
    fun supabaseSearchHistorySync_parsesAndExecutesAuthenticatedRequests() = runBlocking {
        // Test JSON parsing
        val sampleArray = """
            [
              {"query": "Hindia", "updated_at": "2026-12-02T10:00:00Z"},
              {"query": "Tulus", "updated_at": "2026-12-02T09:00:00Z"},
              {"query": "password=oops", "updated_at": "2026-12-02T08:00:00Z"}
            ]
        """.trimIndent()
        val parsed = SupabaseDatabaseService.parseSearchHistoryJson(sampleArray)
        assertEquals(listOf("Hindia", "Tulus"), parsed)

        // Test live OkHttp call handling against SupabaseDatabaseService if configured
        val methodsSeen = mutableListOf<Pair<String, String>>()
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                methodsSeen.add(req.method to req.url.encodedPath)
                val body = if (req.method == "GET") sampleArray else "[]"
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val db = SupabaseDatabaseService(client = mockClient)
        if (SupabaseConfig.isConfigured) {
            val fetched = db.fetchSearchHistoryRemote("user-1", "jwt-token")
            assertTrue(fetched.isSuccess)
            assertEquals(listOf("Hindia", "Tulus"), fetched.getOrNull())
            assertTrue(db.upsertSearchHistoryRemote("user-1", "NIKI", "jwt-token").isSuccess)
            assertTrue(db.deleteSearchHistoryItemRemote("user-1", "Hindia", "jwt-token").isSuccess)
            assertTrue(db.clearSearchHistoryRemote("user-1", "jwt-token").isSuccess)
            assertEquals(4, methodsSeen.size)
        }
    }

    // =========================================================================
    // BMKG WEATHER REALTIME & FALLBACK TESTS (1 - 7)
    // =========================================================================

    @Test
    fun bmkgWeatherService_caches15Min_supportsForceRefresh_andHandlesUnavailableErrorCleanly() = runBlocking {
        val networkCalls = AtomicInteger(0)
        var failNext = false

        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val count = networkCalls.incrementAndGet()
                val urlStr = chain.request().url.toString()
                assertTrue(urlStr.startsWith("https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4="))
                if (failNext) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .body("".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val temp = 27 + count
                    val json = """
                        {
                          "data": [{
                            "lokasi": {"kotkab": "Jakarta Pusat", "kecamatan": "Kemayoran", "provinsi": "DKI Jakarta"},
                            "cuaca": [[{
                              "local_datetime": "2026-12-02 15:00:00",
                              "t": $temp,
                              "hu": 75,
                              "weather_desc": "Berawan"
                            }]]
                          }]
                        }
                    """.trimIndent()
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(json.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        val service = BmkgWeatherService(client = fakeClient)
        val jkt = BmkgWeatherService.DEFAULT_REGION

        // 1. First fetch hits network
        val firstRes = service.fetchForecast(jkt, usedDeviceLocation = false, forceRefresh = false)
        assertTrue(firstRes.isSuccess)
        assertEquals(1, networkCalls.get())
        assertTrue(firstRes.getOrThrow().fetchedAtWibLabel.endsWith("WIB"))

        // 2. Second fetch within cache TTL hits cache (no excessive network call)
        val cachedRes = service.fetchForecast(jkt, usedDeviceLocation = false, forceRefresh = false)
        assertTrue(cachedRes.isSuccess)
        assertEquals(1, networkCalls.get())

        // 3. Manual/periodic forceRefresh bypasses cache
        val forcedRes = service.fetchForecast(jkt, usedDeviceLocation = false, forceRefresh = true)
        assertTrue(forcedRes.isSuccess)
        assertEquals(2, networkCalls.get())
        assertEquals(29, forcedRes.getOrThrow().temperatureCelsius)

        // 4. Error response fails cleanly rather than returning fake weather
        failNext = true
        val failedRes = service.fetchForecast(jkt, usedDeviceLocation = false, forceRefresh = true)
        assertTrue(failedRes.isFailure)
    }

    @Test
    fun bmkgWeatherMusicCard_displaysWibTimestamp_manualRefresh_andUnavailableStateWithoutFakeSongs() {
        var refreshed = false
        val bandung = BmkgWeatherService.findByAdm4("32.73.03.1004")

        var weatherState by mutableStateOf(
            WeatherSectionState(
                isLoading = false,
                forecast = WeatherForecastInfo(
                    region = bandung,
                    conditionDesc = "Cerah Berawan",
                    temperatureCelsius = 25,
                    humidityPercent = 72,
                    updatedAtLabel = "Prakiraan 15:00 WIB",
                    atmosphericPrompt = "Bandung sedang cerah berawan.",
                    moodBucket = WeatherMoodBucket.CLOUDY_COOL,
                    fetchedAtWibLabel = "15:02 WIB"
                ),
                songs = listOf(sampleSong("wx1", "Langit Senja")),
                selectedRegion = bandung
            )
        )

        composeRule.setContent {
            SoreviaTheme {
                BmkgWeatherMusicCard(
                    state = weatherState,
                    currentSongId = null,
                    isPlaying = false,
                    highContrast = false,
                    onRequestLocation = {},
                    onOpenCityPicker = {},
                    onRetry = { refreshed = true },
                    onPlaySong = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("bmkg_attribution_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Diperbarui 15:02 WIB").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_retry_btn").performClick()
        assertTrue(refreshed)

        // Switch to unavailable error state -> no fake songs, exact unavailable copy visible
        composeRule.runOnUiThread {
            weatherState = WeatherSectionState(
                isLoading = false,
                forecast = null,
                songs = emptyList(),
                errorMessage = "Informasi cuaca sementara tidak tersedia."
            )
        }

        composeRule.onNodeWithTag("bmkg_unavailable_text").assertIsDisplayed()
        composeRule.onNodeWithText("Informasi cuaca sementara tidak tersedia.").assertIsDisplayed()
        composeRule.onNodeWithText("Langit Senja").assertDoesNotExist()
    }
}
